"""Render the short-lived pairing key without calling an external service."""
try:
    import qrcode
    from qrcode.image.svg import SvgPathFillImage
except ImportError:
    qrcode = None


def render(payload):
    return qrcode.make(payload, image_factory=SvgPathFillImage).to_string()
