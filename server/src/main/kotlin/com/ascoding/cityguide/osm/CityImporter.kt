package com.ascoding.cityguide.osm

import com.ascoding.cityguide.cities.CitiesRepository
import com.ascoding.cityguide.cities.CityFinder
import com.ascoding.cityguide.cities.CityImportSource
import com.ascoding.cityguide.foursquare.FoursquareClient
import com.ascoding.cityguide.foursquare.FoursquarePlaceMapper
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.Photo
import com.ascoding.cityguide.model.Place
import com.ascoding.cityguide.overture.OvertureClient
import com.ascoding.cityguide.overture.OverturePlaceMapper
import com.ascoding.cityguide.places.PlacesRepository
import com.ascoding.cityguide.places.mergePlaces
import kotlinx.coroutines.CancellationException
import org.slf4j.LoggerFactory

/**
 * Загружает места города из OpenStreetMap, Overture Maps и Foursquare в базу.
 * Foursquare подключается токеном Hugging Face ([foursquare]); без него места берутся из двух источников.
 */
class CityImporter(
    private val cities: CitiesRepository,
    private val places: PlacesRepository,
    private val overpass: OverpassClient = OverpassClient(),
    private val foursquare: FoursquareClient? = FoursquareClient.fromEnv(),
) : AutoCloseable by overpass {

    private val wikimedia = WikimediaPhotos()

    /** Новый город по объекту OSM; null, если такого нет. Город появляется в базе, только когда места уже получены. */
    suspend fun add(id: String, finder: CityFinder): City? {
        cities.findImported(id)?.let { return it }
        val found = finder.find(id) ?: return null
        val source = CityImportSource(id, found.area, NEW_CITY_LANGUAGES)
        val loaded = load(source)
        cities.add(found, source.nameLanguages)
        save(source, loaded)
        return cities.findImported(id)
    }

    suspend fun update(city: CityImportSource) = save(city, load(city))

    private suspend fun save(city: CityImportSource, loaded: List<Place>) {
        val removed = places.replaceCityPlaces(city.id, loaded)
        cities.markImported(city.id)
        log.info(
            "{}: сохранено {}, удалено устаревших {}. По категориям: {}",
            city.id, loaded.size, removed, loaded.groupingBy { it.category }.eachCount(),
        )
    }

    /** Если один из источников недоступен, бросает ошибку: в базе остаются прежние места. */
    private suspend fun load(city: CityImportSource): List<Place> {
        log.info("{}: запрос к Overpass…", city.id)
        val elements = overpass.query(buildQuery(city.area)).elements
        val osmPlaces = elements
            .mapNotNull { OsmPlaceMapper.toPlace(it, city.nameLanguages) }
            .distinctBy { it.id }
        // Пустой ответ почти наверняка значит сбой Overpass. Без этой проверки
        // синхронизация удалила бы из базы все места города.
        check(osmPlaces.isNotEmpty()) { "Overpass не вернул ни одного места" }

        log.info("{}: запрос к Overture…", city.id)
        val overturePlaces = OvertureClient().places(city.area).mapNotNull(OverturePlaceMapper::toPlace)

        val isUnnamed = { place: Place -> place.name == OsmPlaceMapper.unnamed[place.category] }
        val withOverture = mergePlaces(osmPlaces, overturePlaces, isUnnamed)

        val foursquarePlaces = if (foursquare == null) {
            log.info("{}: Foursquare пропущен, нет HF_TOKEN", city.id)
            emptyList()
        } else {
            log.info("{}: запрос к Foursquare…", city.id)
            foursquare.places(city.area).mapNotNull(FoursquarePlaceMapper::toPlace)
        }
        val merged = mergePlaces(withOverture, foursquarePlaces, isUnnamed)
        log.info(
            "{}: OSM {}, Overture {}, Foursquare {}, вместе без дублей {}",
            city.id, osmPlaces.size, overturePlaces.size, foursquarePlaces.size, merged.size,
        )
        val photos = loadPhotos(city, elements)
        return merged.map { place -> photos[place.id]?.let { place.copy(photo = it) } ?: place }
    }

    /** Фото необязательны: без них город всё равно загружаем. */
    private suspend fun loadPhotos(city: CityImportSource, elements: List<OsmElement>): Map<String, Photo> = try {
        wikimedia.find(elements).also { log.info("{}: фото {}", city.id, it.size) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.warn("{}: Wikimedia недоступна, город будет без фото", city.id, e)
        emptyMap()
    }

    private companion object {
        /** Местные названия часто не прочитать, поэтому сначала русское, потом английское. */
        val NEW_CITY_LANGUAGES = listOf("ru", "en")
        val log = LoggerFactory.getLogger(CityImporter::class.java)
    }
}

/**
 * nwr — node, way и relation: кафе бывает и точкой, и контуром здания.
 * `out center` возвращает для way и relation центральную точку.
 * Места без названия отсеивает [OsmPlaceMapper]: фильтр по нескольким тегам названия слишком тяжёл для Overpass.
 */
private fun buildQuery(area: BoundingBox): String {
    val selectors = OsmPlaceMapper.categories.entries.joinToString("\n") { (key, values) ->
        """  nwr["$key"~"^(${values.keys.joinToString("|")})$"];"""
    }
    val bbox = with(area) { "$minLat,$minLon,$maxLat,$maxLon" }
    return "[out:json][timeout:180][bbox:$bbox];\n(\n$selectors\n);\nout center tags;"
}
