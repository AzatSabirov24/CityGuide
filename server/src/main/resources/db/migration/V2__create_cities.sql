-- Города, для которых сервер импортирует места. Это справочные данные проекта,
-- поэтому они добавляются миграцией и одинаковы во всех окружениях.
CREATE TABLE cities
(
    -- Человекочитаемый идентификатор, используется в API: /places?cityId=almaty
    id             VARCHAR(32) PRIMARY KEY,
    name           TEXT             NOT NULL, -- название для пользователя (на русском)
    name_en        TEXT             NOT NULL,
    name_local     TEXT             NOT NULL, -- название на языке страны, тоже участвует в поиске
    country        TEXT             NOT NULL,
    -- Центр для начального положения карты
    lat            DOUBLE PRECISION NOT NULL,
    lon            DOUBLE PRECISION NOT NULL,
    -- Область в Overpass: 3 600 000 000 + id административной границы (relation) в OSM
    osm_area_id    BIGINT           NOT NULL UNIQUE,
    -- Языки названий мест по приоритету, затем берётся основное name.
    -- В Бангкоке основное name на тайском, поэтому сначала английское.
    name_languages TEXT             NOT NULL DEFAULT 'ru',
    imported_at    TIMESTAMPTZ
);

INSERT INTO cities (id, name, name_en, name_local, country, lat, lon, osm_area_id, name_languages)
VALUES ('almaty', 'Алматы', 'Almaty', 'Алматы', 'Казахстан', 43.2389, 76.8897, 3602465058, 'ru'),
       ('bangkok', 'Бангкок', 'Bangkok', 'กรุงเทพมหานคร', 'Таиланд', 13.7563, 100.5018, 3600092277, 'en,ru'),
       ('hanoi', 'Ханой', 'Hanoi', 'Hà Nội', 'Вьетнам', 21.0285, 105.8542, 3601903516, 'ru');

-- Уже импортированные места относятся к Алматы: до этой миграции других городов не было
ALTER TABLE places ADD COLUMN city_id VARCHAR(32) REFERENCES cities (id);
UPDATE places SET city_id = 'almaty';
ALTER TABLE places ALTER COLUMN city_id SET NOT NULL;

-- Основной запрос: места города по категории
DROP INDEX places_category_idx;
CREATE INDEX places_city_category_idx ON places (city_id, category);

-- Поиск городов без учёта диакритики: "Ha Noi" находит "Hà Nội"
CREATE EXTENSION IF NOT EXISTS unaccent;
