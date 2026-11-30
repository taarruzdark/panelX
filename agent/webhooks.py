"""Input validation and public projection of local webhook cards."""
import math

MAX_SOURCES = 12
MIN_POST_INTERVAL = 1


def text(value, limit, required=False):
    if not isinstance(value, str):
        return None
    value = value.strip()
    if len(value) > limit or (required and not value) or (value and not value.isprintable()):
        return None
    return value


def card_value(value):
    if isinstance(value, str):
        return text(value, 160, required=True)
    if type(value) is bool:
        return value
    if type(value) in (int, float) and abs(value) <= 10**15 and math.isfinite(value):
        return value
    return None


def public_cards(cards):
    return [{key: item[key] for key in ("title", "unit", "value", "updatedAt")} | {"id": ident}
            for ident, item in cards.items()]
