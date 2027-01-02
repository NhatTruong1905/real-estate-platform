-- Run outside a transaction, after the initial chatbot_index schema exists.
-- Additive index: the previous accent-sensitive index can coexist.
CREATE INDEX CONCURRENTLY IF NOT EXISTS chatbot_parents_lexical_folded_idx
    ON chatbot_index.parents USING GIN (to_tsvector('simple', translate(lower(normalize(document::jsonb ->> 'text', NFC)), 'àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ', 'aaaaaaaaaaaaaaaaaeeeeeeeeeeeiiiiiooooooooooooooooouuuuuuuuuuuyyyyyd')))
    WHERE public = 1;
