-- PostGIS добавляет геотипы и геофункции (ST_DWithin, ST_Distance и др.)
CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE places
(
    -- Идентификатор из OpenStreetMap, например "node/559865327" или "way/12345"
    id         VARCHAR(64) PRIMARY KEY,
    name       TEXT             NOT NULL,
    category   VARCHAR(32)      NOT NULL,
    lat        DOUBLE PRECISION NOT NULL,
    lon        DOUBLE PRECISION NOT NULL,
    address    TEXT,
    -- Геоточка вычисляется из lat/lon самой базой и всегда с ними согласована.
    -- Тип geography считает расстояния в метрах по поверхности Земли.
    location   geography(Point, 4326) GENERATED ALWAYS AS (
        ST_SetSRID(ST_MakePoint(lon, lat), 4326)::geography
        ) STORED,
    updated_at TIMESTAMPTZ      NOT NULL DEFAULT now()
);

CREATE INDEX places_category_idx ON places (category);
-- Пространственный индекс: без него запросы «в радиусе» и «в области карты» сканируют всю таблицу
CREATE INDEX places_location_idx ON places USING GIST (location);
