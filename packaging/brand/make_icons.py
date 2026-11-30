"""Writes the Kumanda icon for Android from one geometric definition, matching packaging/brand/kumanda.svg.

    python3 packaging/brand/make_icons.py

Outputs (all vector, no bitmaps):
- android/res/drawable/ic_mark.xml            full icon with its rounded tile, used in the app and below API 26
- android/res/drawable/ic_launcher_fg.xml     adaptive icon foreground (dial, knob, strip) on a 108 dp canvas
- android/res/mipmap-anydpi-v26/ic_launcher.xml  adaptive icon: solid background + foreground
- android/res/mipmap/ic_launcher.xml          alias to ic_mark for API 24-25
The macOS .icns is rendered from the SVG at build time (packaging/macos/build.sh).
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "android" / "res"
AMBER, DIM, KNOB, RIM, TILE, STRIP, KEY = "#F5C878", "#3B4458", "#20252F", "#33FFFFFF", "#171B26", "#E605060A", "#2B3142"


def shapes(scale, dx, dy, tile):
    """Path elements for a 1024-unit design moved and scaled into the target viewport."""
    s = lambda v: round(v * scale, 3)
    x = lambda v: round(v * scale + dx, 3)
    y = lambda v: round(v * scale + dy, 3)
    out = []
    if tile:
        r = 212
        out.append(f'<path android:fillColor="{TILE}" android:pathData="M{x(64 + r)},{y(64)}H{x(960 - r)}'
                   f'A{s(r)},{s(r)} 0 0 1 {x(960)},{y(64 + r)}V{y(960 - r)}A{s(r)},{s(r)} 0 0 1 {x(960 - r)},{y(960)}'
                   f'H{x(64 + r)}A{s(r)},{s(r)} 0 0 1 {x(64)},{y(960 - r)}V{y(64 + r)}A{s(r)},{s(r)} 0 0 1 {x(64 + r)},{y(64)}Z"/>')
    for i in range(21):
        angle = -135 + i * 13.5
        out.append(f'<group android:rotation="{angle}" android:pivotX="{x(512)}" android:pivotY="{y(452)}">'
                   f'<path android:strokeColor="{AMBER if i < 14 else DIM}" android:strokeWidth="{s(22)}" '
                   f'android:strokeLineCap="round" android:pathData="M{x(512)},{y(160)}L{x(512)},{y(196)}"/></group>')

    def circle(cx, cy, r, attrs):
        return (f'<path {attrs} android:pathData="M{x(cx - r)},{y(cy)}A{s(r)},{s(r)} 0 1 1 {x(cx + r)},{y(cy)}'
                f'A{s(r)},{s(r)} 0 1 1 {x(cx - r)},{y(cy)}Z"/>')
    out.append(circle(512, 452, 208, 'android:fillColor="#8C07080C"'))
    out.append(circle(512, 446, 196, f'android:fillColor="{KNOB}"'))
    out.append(circle(512, 446, 194.5, f'android:strokeColor="{RIM}" android:strokeWidth="{s(3)}"'))
    out.append(f'<group android:rotation="40.5" android:pivotX="{x(512)}" android:pivotY="{y(446)}">'
               f'<path android:strokeColor="{AMBER}" android:strokeWidth="{s(30)}" android:strokeLineCap="round" '
               f'android:pathData="M{x(512)},{y(290)}L{x(512)},{y(366)}"/></group>')

    def pill(left, top, width, height, color):
        r = height / 2
        return (f'<path android:fillColor="{color}" android:pathData="M{x(left + r)},{y(top)}H{x(left + width - r)}'
                f'A{s(r)},{s(r)} 0 0 1 {x(left + width - r)},{y(top + height)}H{x(left + r)}'
                f'A{s(r)},{s(r)} 0 0 1 {x(left + r)},{y(top)}Z"/>')
    out.append(pill(262, 782, 500, 92, STRIP))
    out.append(pill(288, 804, 136, 48, KEY))
    out.append(pill(444, 804, 136, 48, AMBER))
    out.append(pill(600, 804, 136, 48, KEY))
    return "\n    ".join(out)


def vector(size_dp, viewport, body):
    return (f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{size_dp}dp" '
            f'android:height="{size_dp}dp" android:viewportWidth="{viewport}" android:viewportHeight="{viewport}">\n'
            f'    {body}\n</vector>\n')


def main():
    (RES / "drawable").mkdir(parents=True, exist_ok=True)
    # Full icon: the 1024 design in a 64-unit viewport.
    (RES / "drawable" / "ic_mark.xml").write_text(vector(64, 64, shapes(64 / 1024, 0, 0, True)), encoding="utf-8")
    # Adaptive foreground: 108-unit canvas, artwork inside the 66-unit safe circle (scaled so the tile edge is cut).
    scale = 76 / 896
    offset = 54 - 512 * scale
    (RES / "drawable" / "ic_launcher_fg.xml").write_text(
        vector(108, 108, shapes(scale, offset, offset + 2, False)), encoding="utf-8")
    (RES / "mipmap-anydpi-v26").mkdir(parents=True, exist_ok=True)
    (RES / "mipmap-anydpi-v26" / "ic_launcher.xml").write_text(
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        f'    <background android:drawable="@color/launcher_background"/>\n'
        '    <foreground android:drawable="@drawable/ic_launcher_fg"/>\n</adaptive-icon>\n', encoding="utf-8")
    (RES / "values").mkdir(parents=True, exist_ok=True)
    (RES / "values" / "launcher.xml").write_text(
        # Lighter than the tile so the icon still stands out on dark launcher backgrounds.
        '<resources>\n    <color name="launcher_background">#2A3246</color>\n</resources>\n', encoding="utf-8")
    (RES / "mipmap").mkdir(parents=True, exist_ok=True)
    (RES / "mipmap" / "ic_launcher.xml").write_text(
        '<inset xmlns:android="http://schemas.android.com/apk/res/android" android:drawable="@drawable/ic_mark"/>\n',
        encoding="utf-8")
    print("Android ikonları yazıldı.")


if __name__ == "__main__":
    main()
