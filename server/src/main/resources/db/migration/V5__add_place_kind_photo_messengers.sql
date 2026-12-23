-- kind точнее категории: пекарня, банкомат, музей
ALTER TABLE places
    ADD COLUMN kind TEXT,
    ADD COLUMN whatsapp TEXT,
    ADD COLUMN telegram TEXT,
    ADD COLUMN photo_url TEXT,
    ADD COLUMN photo_page TEXT,
    ADD COLUMN photo_credit TEXT;
