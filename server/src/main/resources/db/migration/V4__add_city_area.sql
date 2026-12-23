-- Города теперь добавляют пользователи. Граница в OSM есть не у всех (Стамбул и Дубай —
-- просто точки), поэтому город — это прямоугольник, а не административная область.
ALTER TABLE cities
    ADD COLUMN min_lon DOUBLE PRECISION,
    ADD COLUMN min_lat DOUBLE PRECISION,
    ADD COLUMN max_lon DOUBLE PRECISION,
    ADD COLUMN max_lat DOUBLE PRECISION;

UPDATE cities SET min_lon = 76.773, min_lat = 43.038, max_lon = 77.152, max_lat = 43.394 WHERE id = 'almaty';
UPDATE cities SET min_lon = 100.330, min_lat = 13.495, max_lon = 100.903, max_lat = 13.949 WHERE id = 'bangkok';
UPDATE cities SET min_lon = 105.304, min_lat = 20.578, max_lon = 106.012, max_lat = 21.345 WHERE id = 'hanoi';

ALTER TABLE cities
    ALTER COLUMN min_lon SET NOT NULL,
    ALTER COLUMN min_lat SET NOT NULL,
    ALTER COLUMN max_lon SET NOT NULL,
    ALTER COLUMN max_lat SET NOT NULL,
    DROP COLUMN osm_area_id;

-- Прямоугольники соседних городов пересекаются: одно место может быть в обоих
ALTER TABLE places DROP CONSTRAINT places_pkey;
ALTER TABLE places ADD PRIMARY KEY (city_id, id);
