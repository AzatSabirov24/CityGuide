-- ID наших мест в Google. Остальные данные Google хранить запрещают его правила.
-- Без внешнего ключа: импорт пересоздаёт places, а искать место заново — платный запрос.
CREATE TABLE google_places (
    place_id   VARCHAR(64) PRIMARY KEY,
    google_id  TEXT,                               -- NULL: в Google такого места нет
    checked_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX google_places_checked_at_idx ON google_places (checked_at);
