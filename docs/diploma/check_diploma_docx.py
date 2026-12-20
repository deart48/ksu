# -*- coding: utf-8 -*-
"""Автопроверка черновика пояснительной записки по жёстким правилам ГОСТ-скила."""

from __future__ import annotations

import sys
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET

NS = {"w": "http://schemas.openxmlformats.org/wordprocessingml/2006/main"}
W = "{http://schemas.openxmlformats.org/wordprocessingml/2006/main}"
FORBIDDEN = ("\u2014", "\u2013")
EXPECTED_SZ = "28"  # 14 pt in half-points
FONT_ATTRS = (
    f"{W}ascii",
    f"{W}hAnsi",
    f"{W}eastAsia",
    f"{W}cs",
)


def local(tag: str) -> str:
    return tag.rsplit("}", 1)[-1]


def check_rpr(rpr: ET.Element, where: str, errors: list[str]) -> None:
    sz = rpr.find("w:sz", NS)
    sz_cs = rpr.find("w:szCs", NS)
    if sz is None or sz.get(f"{W}val") != EXPECTED_SZ:
        errors.append(f"{where}: w:sz is not 14 pt")
    if sz_cs is None or sz_cs.get(f"{W}val") != EXPECTED_SZ:
        errors.append(f"{where}: w:szCs is not 14 pt")
    fonts = rpr.find("w:rFonts", NS)
    if fonts is None:
        errors.append(f"{where}: missing w:rFonts")
        return
    for attr in FONT_ATTRS:
        value = fonts.get(attr)
        if value != "Times New Roman":
            errors.append(f"{where}: {local(attr)} font is {value!r}")


def check_xml(name: str, data: bytes, errors: list[str]) -> None:
    text = data.decode("utf-8")
    for char in FORBIDDEN:
        if char in text:
            errors.append(f"{name}: forbidden dash U+{ord(char):04X} found")

    root = ET.fromstring(data)
    if name == "word/styles.xml":
        for style in root.findall("w:style", NS):
            style_id = style.get(f"{W}styleId") or "unknown"
            rpr = style.find("w:rPr", NS)
            if rpr is None:
                errors.append(f"{name} style {style_id}: missing rPr")
            else:
                check_rpr(rpr, f"{name} style {style_id}", errors)
        defaults = root.find(".//w:docDefaults/w:rPrDefault/w:rPr", NS)
        if defaults is None:
            errors.append(f"{name}: missing docDefaults rPr")
        else:
            check_rpr(defaults, f"{name} docDefaults", errors)

    for index, rpr in enumerate(root.findall(".//w:rPr", NS), start=1):
        check_rpr(rpr, f"{name} rPr#{index}", errors)

    # Every text run must carry an explicit 14 pt rPr.
    if name.endswith("document.xml") or "header" in name or "footer" in name:
        for index, run in enumerate(root.findall(".//w:r", NS), start=1):
            texts = [node.text or "" for node in run.findall("w:t", NS)]
            if not any(texts) and run.find("w:instrText", NS) is None and run.find("w:fldChar", NS) is None:
                continue
            rpr = run.find("w:rPr", NS)
            if rpr is None:
                errors.append(f"{name} run#{index}: missing rPr")
            else:
                check_rpr(rpr, f"{name} run#{index}", errors)


def main() -> int:
    path = Path(sys.argv[1] if len(sys.argv) > 1 else Path(__file__).with_name("MyVoronesh-diploma-draft.docx"))
    if not path.exists():
        print(f"FAIL: file not found: {path}")
        return 1

    errors: list[str] = []
    with zipfile.ZipFile(path) as archive:
        for name in archive.namelist():
            if not name.endswith(".xml"):
                continue
            if not (
                name == "word/document.xml"
                or name == "word/styles.xml"
                or name.startswith("word/header")
                or name.startswith("word/footer")
                or name == "word/footnotes.xml"
                or name == "word/endnotes.xml"
                or name == "word/numbering.xml"
            ):
                continue
            check_xml(name, archive.read(name), errors)

        document = archive.read("word/document.xml").decode("utf-8")
        if "myvoronez.deartdevops.tech" in document:
            errors.append("document.xml: old stand domain is still present")
        if "my-voronesh.site" not in document:
            errors.append("document.xml: expected domain my-voronesh.site is missing")

    if errors:
        print(f"FAIL: {len(errors)} issue(s) in {path}")
        for item in errors[:80]:
            print(f"- {item}")
        if len(errors) > 80:
            print(f"- ... and {len(errors) - 80} more")
        return 1

    print(f"PASS: {path}")
    print("- all checked runs and styles are Times New Roman 14 pt")
    print("- no U+2014 or U+2013 characters")
    print("- domain my-voronesh.site is present, old domain is absent")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
