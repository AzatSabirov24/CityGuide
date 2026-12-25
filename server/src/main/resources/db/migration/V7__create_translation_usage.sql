-- Сколько символов отправлено в Google Translate за месяц: сверх бесплатного лимита перевод платный.
CREATE TABLE translation_usage (
    month      VARCHAR(7) PRIMARY KEY,             -- 2026-12
    characters INTEGER NOT NULL DEFAULT 0
);
