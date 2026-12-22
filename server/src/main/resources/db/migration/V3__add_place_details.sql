-- Подробности о месте из тегов OSM. Заполняются при импорте, у многих мест их нет.
ALTER TABLE places
    ADD COLUMN opening_hours TEXT, -- в формате OSM: "Mo-Fr 09:00-18:00; Sa 10:00-16:00"
    ADD COLUMN phone         TEXT,
    ADD COLUMN website       TEXT, -- всегда http(s)
    ADD COLUMN instagram     TEXT, -- имя аккаунта без @
    ADD COLUMN cuisine       TEXT; -- значения OSM через ";": "pizza;italian"
