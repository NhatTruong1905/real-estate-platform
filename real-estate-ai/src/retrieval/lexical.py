"""Shared Vietnamese normalization for PostgreSQL lexical retrieval."""

import re

from src.retrieval.criteria import normalize


# Built-in immutable PostgreSQL functions: no unaccent extension required.
# Keep deploy/postgres_lexical_index.sql in sync with this expression.
LEXICAL_VECTOR_SQL = (
    "to_tsvector('simple', translate(lower(normalize(document::jsonb ->> 'text', NFC)), "
    "'àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ', "
    "'aaaaaaaaaaaaaaaaaeeeeeeeeeeeiiiiiooooooooooooooooouuuuuuuuuuuyyyyyd'))"
)
LEXICAL_INDEX_NAME = "chatbot_parents_lexical_folded_idx"


def query_terms(text):
    """Bound query size and strip tsquery operators before parameter binding."""
    return list(dict.fromkeys(re.findall(r"[^\W_]+", normalize(text))))[:24]
