"""Writes gui/i18n/<code>.json from the tab-separated tables in this folder (tr, en, de, fr, es per line).

    python3 packaging/i18n/build.py
"""
import json
from pathlib import Path

HERE = Path(__file__).resolve().parent
OUT = HERE.parents[1] / "gui" / "i18n"
CODES = ("en", "de", "fr", "es")


def main():
    tables = {code: {} for code in CODES}
    for path in sorted(HERE.glob("*.tsv")):
        for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
            if not line.strip() or line.startswith("#"):
                continue
            cells = line.split("\t")
            if len(cells) != 5:
                raise SystemExit(f"{path.name}:{number}: 5 sütun bekleniyordu, {len(cells)} var")
            for code, value in zip(CODES, cells[1:]):
                tables[code][cells[0]] = value
    OUT.mkdir(parents=True, exist_ok=True)
    for code, table in tables.items():
        (OUT / f"{code}.json").write_text(json.dumps(table, ensure_ascii=False, indent=1, sort_keys=True) + "\n",
                                          encoding="utf-8")
    print(f"{len(tables['en'])} anahtar, {len(CODES)} dil yazıldı.")


if __name__ == "__main__":
    main()
