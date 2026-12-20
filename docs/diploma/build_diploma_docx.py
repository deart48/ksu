# -*- coding: utf-8 -*-
"""Сборка черновика пояснительной записки MyVoronesh по ГОСТ-скилу."""

from __future__ import annotations

import re
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET

from docx import Document
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_LINE_SPACING, WD_TAB_ALIGNMENT
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Mm, Pt, RGBColor, Twips
from docx.table import Table
from docx.text.paragraph import Paragraph

ROOT = Path(__file__).resolve().parent
OUTPUT = ROOT / "MyVoronesh-diploma-draft.docx"

STRUCTURAL = {
    "РЕФЕРАТ",
    "СОДЕРЖАНИЕ",
    "ТЕРМИНЫ И ОПРЕДЕЛЕНИЯ",
    "ПЕРЕЧЕНЬ СОКРАЩЕНИЙ И ОБОЗНАЧЕНИЙ",
    "ВВЕДЕНИЕ",
    "ЗАКЛЮЧЕНИЕ",
    "СПИСОК ИСПОЛЬЗОВАННЫХ ИСТОЧНИКОВ",
}

SKIP_PREFIXES = (
    "Образец.",
    "Черновик.",
    "Примечание",
    "Источники 1-22",
)

UNIT_RE = re.compile(
    r"(\d(?:[\d\s]*\d)?)\s+(мм|см|м|км|пт|МиБ|МБ|байт|минут|мин|суток|процентов)\b"
)
FORMULA_RE = re.compile(r"^(?P<body>.+),\s*\((?P<num>\d+)\)\s*$")
TABLE_CAPTION_RE = re.compile(r"^Таблица\s+\d")
HEADING_RE = re.compile(r"^(#{1,3})\s+(.*)$")


def sanitize(text: str) -> str:
    text = text.replace("\u2014", "-").replace("\u2013", "-")
    text = text.replace("`", "")
    text = UNIT_RE.sub(lambda m: m.group(1).replace(" ", "\u00a0") + "\u00a0" + m.group(2), text)
    return text


def set_run_font(run, *, bold: bool = False) -> None:
    run.bold = bold
    run.italic = False
    run.font.name = "Times New Roman"
    run.font.size = Pt(14)
    run.font.color.rgb = RGBColor(0, 0, 0)
    run.font.italic = False
    rpr = run._element.get_or_add_rPr()
    rfonts = rpr.find(qn("w:rFonts"))
    if rfonts is None:
        rfonts = OxmlElement("w:rFonts")
        rpr.append(rfonts)
    for attr in ("w:ascii", "w:hAnsi", "w:eastAsia", "w:cs"):
        rfonts.set(qn(attr), "Times New Roman")
    for tag in ("w:sz", "w:szCs"):
        node = rpr.find(qn(tag))
        if node is None:
            node = OxmlElement(tag)
            rpr.append(node)
        node.set(qn("w:val"), "28")


def set_paragraph_format(
    paragraph: Paragraph,
    *,
    align: str = "justify",
    first_line: bool = True,
    space_before: int = 0,
    space_after: int = 0,
    line_single: bool = False,
    keep_with_next: bool = False,
    page_break_before: bool = False,
) -> None:
    fmt = paragraph.paragraph_format
    fmt.space_before = Pt(space_before)
    fmt.space_after = Pt(space_after)
    fmt.line_spacing_rule = WD_LINE_SPACING.SINGLE if line_single else WD_LINE_SPACING.ONE_POINT_FIVE
    fmt.widow_control = True
    fmt.keep_together = True
    fmt.keep_with_next = keep_with_next
    fmt.page_break_before = page_break_before
    if align == "justify":
        paragraph.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    elif align == "center":
        paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
    elif align == "right":
        paragraph.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    else:
        paragraph.alignment = WD_ALIGN_PARAGRAPH.LEFT
    fmt.first_line_indent = Cm(1.25) if first_line else Cm(0)
    fmt.left_indent = Cm(0)
    fmt.right_indent = Cm(0)


def add_text(paragraph: Paragraph, text: str, *, bold: bool = False) -> None:
    run = paragraph.add_run(sanitize(text))
    set_run_font(run, bold=bold)


def shade_header_row(table: Table) -> None:
    for cell in table.rows[0].cells:
        tc = cell._tc
        tcpr = tc.get_or_add_tcPr()
        shd = tcpr.find(qn("w:shd"))
        if shd is None:
            shd = OxmlElement("w:shd")
            tcpr.append(shd)
        shd.set(qn("w:val"), "clear")
        shd.set(qn("w:color"), "auto")
        shd.set(qn("w:fill"), "FFFFFF")


def set_cell_border(cell) -> None:
    tc = cell._tc
    tcpr = tc.get_or_add_tcPr()
    tc_borders = tcpr.find(qn("w:tcBorders"))
    if tc_borders is None:
        tc_borders = OxmlElement("w:tcBorders")
        tcpr.append(tc_borders)
    for edge in ("top", "left", "bottom", "right"):
        element = tc_borders.find(qn(f"w:{edge}"))
        if element is None:
            element = OxmlElement(f"w:{edge}")
            tc_borders.append(element)
        element.set(qn("w:val"), "single")
        element.set(qn("w:sz"), "4")
        element.set(qn("w:space"), "0")
        element.set(qn("w:color"), "000000")


def configure_styles(document: Document) -> None:
    normal = document.styles["Normal"]
    normal.font.name = "Times New Roman"
    normal.font.size = Pt(14)
    normal.font.color.rgb = RGBColor(0, 0, 0)
    normal.paragraph_format.line_spacing = 1.5
    rpr = normal.element.get_or_add_rPr()
    rfonts = rpr.find(qn("w:rFonts"))
    if rfonts is None:
        rfonts = OxmlElement("w:rFonts")
        rpr.append(rfonts)
    for attr in ("w:ascii", "w:hAnsi", "w:eastAsia", "w:cs"):
        rfonts.set(qn(attr), "Times New Roman")

    for style in document.styles:
        try:
            style.font.name = "Times New Roman"
            style.font.size = Pt(14)
            style.font.color.rgb = RGBColor(0, 0, 0)
        except (AttributeError, ValueError):
            continue
        element = getattr(style, "element", None)
        if element is None:
            continue
        rpr = element.find(qn("w:rPr"))
        if rpr is None:
            rpr = OxmlElement("w:rPr")
            element.append(rpr)
        rfonts = rpr.find(qn("w:rFonts"))
        if rfonts is None:
            rfonts = OxmlElement("w:rFonts")
            rpr.append(rfonts)
        for attr in ("w:ascii", "w:hAnsi", "w:eastAsia", "w:cs"):
            rfonts.set(qn(attr), "Times New Roman")
        for tag in ("w:sz", "w:szCs"):
            node = rpr.find(qn(tag))
            if node is None:
                node = OxmlElement(tag)
                rpr.append(node)
            node.set(qn("w:val"), "28")


def configure_section(document: Document) -> None:
    section = document.sections[0]
    section.page_width = Mm(210)
    section.page_height = Mm(297)
    section.left_margin = Mm(30)
    section.right_margin = Mm(15)
    section.top_margin = Mm(20)
    section.bottom_margin = Mm(20)
    section.header_distance = Mm(10)
    section.footer_distance = Mm(10)
    section.different_first_page_header_footer = True

    sectpr = section._sectPr
    pg_num = sectpr.find(qn("w:pgNumType"))
    if pg_num is None:
        pg_num = OxmlElement("w:pgNumType")
        sectpr.append(pg_num)
    pg_num.set(qn("w:start"), "1")

    # Empty first-page footer: title page is counted but not numbered.
    first_footer = section.first_page_footer
    first_footer.is_linked_to_previous = False
    if first_footer.paragraphs:
        first_footer.paragraphs[0].clear()

    footer = section.footer
    footer.is_linked_to_previous = False
    paragraph = footer.paragraphs[0]
    paragraph.clear()
    set_paragraph_format(paragraph, align="center", first_line=False)
    run = paragraph.add_run()
    set_run_font(run)
    fld_begin = OxmlElement("w:fldChar")
    fld_begin.set(qn("w:fldCharType"), "begin")
    instr = OxmlElement("w:instrText")
    instr.set(qn("xml:space"), "preserve")
    instr.text = " PAGE "
    fld_end = OxmlElement("w:fldChar")
    fld_end.set(qn("w:fldCharType"), "end")
    run._r.append(fld_begin)
    run2 = paragraph.add_run()
    set_run_font(run2)
    run2._r.append(instr)
    run3 = paragraph.add_run()
    set_run_font(run3)
    run3._r.append(fld_end)


def add_title_page(document: Document) -> None:
    lines_center = [
        "МИНОБРНАУКИ РОССИИ",
        "ФЕДЕРАЛЬНОЕ ГОСУДАРСТВЕННОЕ БЮДЖЕТНОЕ ОБРАЗОВАТЕЛЬНОЕ УЧРЕЖДЕНИЕ ВЫСШЕГО ОБРАЗОВАНИЯ",
        "«ВОРОНЕЖСКИЙ ГОСУДАРСТВЕННЫЙ УНИВЕРСИТЕТ»",
        "(ФГБОУ ВО «ВГУ»)",
        "Факультет компьютерных наук",
        "Кафедра программирования и информационных технологий",
    ]
    for line in lines_center:
        p = document.add_paragraph()
        set_paragraph_format(p, align="center", first_line=False)
        add_text(p, line, bold=True)

    for _ in range(2):
        p = document.add_paragraph()
        set_paragraph_format(p, align="center", first_line=False)
        add_text(p, "")

    p = document.add_paragraph()
    set_paragraph_format(p, align="center", first_line=False)
    add_text(p, "Разработка кроссплатформенной системы интерактивных городских квестов «MyVoronesh»", bold=True)

    p = document.add_paragraph()
    set_paragraph_format(p, align="center", first_line=False)
    add_text(p, "Выпускная квалификационная работа", bold=True)

    p = document.add_paragraph()
    set_paragraph_format(p, align="center", first_line=False)
    add_text(p, "09.03.02 Информационные системы и технологии")

    p = document.add_paragraph()
    set_paragraph_format(p, align="center", first_line=False)
    add_text(p, "Профиль «Программная инженерия в информационных системах»")

    for _ in range(2):
        p = document.add_paragraph()
        set_paragraph_format(p, align="left", first_line=False)
        add_text(p, "")

    signatures = [
        "Зав. кафедрой __________ Махортов С. Д. д. ф.-м. н., профессор __.__.20__",
        "Обучающийся __________ Нечаева К. В.",
        "Руководитель __________ Тарасов В. С. ст. преподаватель",
        "Консультант __________ Ушаков В. А. ассистент",
    ]
    for line in signatures:
        p = document.add_paragraph()
        set_paragraph_format(p, align="left", first_line=False)
        add_text(p, line)

    for _ in range(2):
        p = document.add_paragraph()
        set_paragraph_format(p, align="center", first_line=False)
        add_text(p, "")

    p = document.add_paragraph()
    set_paragraph_format(p, align="center", first_line=False)
    add_text(p, "Воронеж 2026")


def add_structural_heading(document: Document, text: str) -> None:
    p = document.add_paragraph()
    set_paragraph_format(p, align="center", first_line=False, page_break_before=True, keep_with_next=True)
    add_text(p, text.upper(), bold=True)
    p.style = document.styles["Heading 1"]
    # Re-apply after style assignment, because Heading styles may reset formatting.
    set_paragraph_format(p, align="center", first_line=False, page_break_before=True, keep_with_next=True)
    for run in p.runs:
        set_run_font(run, bold=True)


def add_section_heading(document: Document, text: str, level: int) -> None:
    p = document.add_paragraph()
    page_break = level == 1
    set_paragraph_format(
        p,
        align="left",
        first_line=True,
        page_break_before=page_break,
        keep_with_next=True,
    )
    add_text(p, text, bold=True)
    style_name = "Heading 1" if level == 1 else "Heading 2" if level == 2 else "Heading 3"
    p.style = document.styles[style_name]
    set_paragraph_format(
        p,
        align="left",
        first_line=True,
        page_break_before=page_break,
        keep_with_next=True,
    )
    for run in p.runs:
        set_run_font(run, bold=True)


def add_body(document: Document, text: str) -> None:
    p = document.add_paragraph()
    set_paragraph_format(p, align="justify", first_line=True)
    add_text(p, text)


def add_center(document: Document, text: str, *, bold: bool = False) -> None:
    p = document.add_paragraph()
    set_paragraph_format(p, align="center", first_line=False)
    add_text(p, text, bold=bold)


def add_list_item(document: Document, text: str) -> None:
    p = document.add_paragraph()
    set_paragraph_format(p, align="justify", first_line=False)
    p.paragraph_format.left_indent = Cm(1.25)
    add_text(p, text)


def add_table_caption(document: Document, text: str) -> None:
    p = document.add_paragraph()
    set_paragraph_format(p, align="left", first_line=False, keep_with_next=True)
    add_text(p, text)


def add_formula(document: Document, body: str, number: str) -> None:
    table = document.add_table(rows=1, cols=2)
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = True
    left, right = table.rows[0].cells
    left.text = ""
    right.text = ""
    p_left = left.paragraphs[0]
    set_paragraph_format(p_left, align="center", first_line=False)
    add_text(p_left, body)
    p_right = right.paragraphs[0]
    set_paragraph_format(p_right, align="right", first_line=False)
    add_text(p_right, f"({number})")
    for cell in (left, right):
        tc = cell._tc
        tcpr = tc.get_or_add_tcPr()
        borders = OxmlElement("w:tcBorders")
        for edge in ("top", "left", "bottom", "right"):
            element = OxmlElement(f"w:{edge}")
            element.set(qn("w:val"), "nil")
            borders.append(element)
        tcpr.append(borders)


def add_markdown_table(document: Document, rows: list[list[str]]) -> None:
    table = document.add_table(rows=len(rows), cols=len(rows[0]))
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = True
    for r_index, row in enumerate(rows):
        for c_index, value in enumerate(row):
            cell = table.rows[r_index].cells[c_index]
            cell.text = ""
            paragraph = cell.paragraphs[0]
            set_paragraph_format(paragraph, align="left", first_line=False, line_single=True)
            add_text(paragraph, value, bold=(r_index == 0))
            set_cell_border(cell)
    shade_header_row(table)


def parse_table_row(line: str) -> list[str]:
    parts = [part.strip() for part in line.strip().strip("|").split("|")]
    return parts


def is_table_separator(line: str) -> bool:
    stripped = line.strip().strip("|").replace(":", "").replace("-", "").replace("|", "").replace(" ", "")
    return stripped == ""


def collect_headings(paths: list[Path]) -> list[tuple[int, str]]:
    headings: list[tuple[int, str]] = [(1, "СОДЕРЖАНИЕ")]
    started = False
    for path in paths:
        for raw in path.read_text(encoding="utf-8").splitlines():
            match = HEADING_RE.match(raw)
            if not match:
                continue
            level = len(match.group(1))
            title = sanitize(match.group(2).strip())
            if path.name.startswith("02-") and title == "Титульный лист":
                continue
            if path.name.startswith("02-") and not started:
                if title == "РЕФЕРАТ":
                    started = True
                else:
                    continue
            if title in {"Титульный лист и вступительная часть", "План приложений"}:
                continue
            if title.startswith("ПРИЛОЖЕНИЕ "):
                headings.append((1, title))
            elif level == 1 and (title in STRUCTURAL or title[:1].isdigit()):
                headings.append((1, title))
            elif level == 2:
                headings.append((2, title))
            elif level == 3:
                headings.append((3, title))
    # Unique preserve order
    seen = set()
    unique = []
    for item in headings:
        if item[1] == "СОДЕРЖАНИЕ":
            unique.append(item)
            continue
        if item in seen:
            continue
        seen.add(item)
        unique.append(item)
    return unique


def add_contents(document: Document, headings: list[tuple[int, str]]) -> None:
    add_structural_heading(document, "СОДЕРЖАНИЕ")
    add_body(
        document,
        "Номера страниц в содержании будут проставлены после конвертации документа в PDF. Ниже приведён перечень заголовков до третьего уровня.",
    )
    for level, title in headings:
        if title == "СОДЕРЖАНИЕ":
            continue
        p = document.add_paragraph()
        set_paragraph_format(p, align="left", first_line=False)
        if level == 2:
            p.paragraph_format.left_indent = Cm(0.75)
        elif level == 3:
            p.paragraph_format.left_indent = Cm(1.5)
        add_text(p, title, bold=(level == 1))


def render_markdown(
    document: Document,
    path: Path,
    *,
    skip_until: str | None = None,
    stop_before: str | None = None,
) -> None:
    lines = path.read_text(encoding="utf-8").splitlines()
    i = 0
    skipping = skip_until is not None
    while i < len(lines):
        line = lines[i].rstrip()
        if stop_before and line.startswith("## ") and line[3:].strip() == stop_before:
            break
        if skipping:
            if line.startswith("## ") and line[3:].strip() == skip_until:
                skipping = False
            else:
                i += 1
                continue

        if not line.strip():
            i += 1
            continue
        if line.startswith(SKIP_PREFIXES):
            i += 1
            continue

        heading = HEADING_RE.match(line)
        if heading:
            level = len(heading.group(1))
            title = heading.group(2).strip()
            if title in {"Титульный лист", "Титульный лист и вступительная часть"}:
                i += 1
                continue
            if title in STRUCTURAL or title.startswith("ПРИЛОЖЕНИЕ "):
                add_structural_heading(document, title)
            elif level == 1 and title[:1].isdigit():
                add_section_heading(document, title, 1)
            elif level == 1:
                add_structural_heading(document, title)
            else:
                add_section_heading(document, title, level)
            i += 1
            continue

        if TABLE_CAPTION_RE.match(line):
            add_table_caption(document, line)
            i += 1
            continue

        if line.strip().startswith("|") and i + 1 < len(lines) and is_table_separator(lines[i + 1]):
            rows = [parse_table_row(line)]
            i += 2
            while i < len(lines) and lines[i].strip().startswith("|"):
                rows.append(parse_table_row(lines[i]))
                i += 1
            add_markdown_table(document, rows)
            continue

        formula = FORMULA_RE.match(line.strip())
        if formula:
            add_formula(document, formula.group("body"), formula.group("num"))
            i += 1
            continue

        if line.startswith("- "):
            add_list_item(document, "- " + line[2:].strip())
            i += 1
            continue

        if re.match(r"^\d+\.\s+", line):
            add_list_item(document, line.strip())
            i += 1
            continue

        if line.strip() in {"(справочное)", "(обязательное)"}:
            add_center(document, line.strip())
            i += 1
            continue

        # Appendix subtitle right after status.
        if i > 0 and lines[i - 1].strip() in {"(справочное)", "(обязательное)"}:
            add_center(document, line.strip(), bold=True)
            i += 1
            continue

        add_body(document, line.strip())
        i += 1


def force_xml_compliance(docx_path: Path) -> None:
    tmp_path = docx_path.with_suffix(".tmp.docx")
    with zipfile.ZipFile(docx_path, "r") as source, zipfile.ZipFile(tmp_path, "w", zipfile.ZIP_DEFLATED) as target:
        for item in source.infolist():
            data = source.read(item.filename)
            if item.filename.endswith(".xml"):
                text = data.decode("utf-8").replace("\u2014", "-").replace("\u2013", "-")
                data = text.encode("utf-8")
                if item.filename in {
                    "word/document.xml",
                    "word/styles.xml",
                    "word/footnotes.xml",
                    "word/endnotes.xml",
                    "word/numbering.xml",
                } or item.filename.startswith("word/header") or item.filename.startswith("word/footer"):
                    data = force_rpr_in_xml(data)
            target.writestr(item, data)
    tmp_path.replace(docx_path)


def force_rpr_in_xml(data: bytes) -> bytes:
    ET.register_namespace("w", "http://schemas.openxmlformats.org/wordprocessingml/2006/main")
    ET.register_namespace("r", "http://schemas.openxmlformats.org/officeDocument/2006/relationships")
    ET.register_namespace("wp", "http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing")
    root = ET.fromstring(data)
    ns = {"w": "http://schemas.openxmlformats.org/wordprocessingml/2006/main"}
    w = "{http://schemas.openxmlformats.org/wordprocessingml/2006/main}"

    def ensure_rpr(rpr: ET.Element) -> None:
        fonts = rpr.find("w:rFonts", ns)
        if fonts is None:
            fonts = ET.SubElement(rpr, f"{w}rFonts")
        for attr in ("ascii", "hAnsi", "eastAsia", "cs"):
            fonts.set(f"{w}{attr}", "Times New Roman")
        for tag in ("sz", "szCs"):
            node = rpr.find(f"w:{tag}", ns)
            if node is None:
                node = ET.SubElement(rpr, f"{w}{tag}")
            node.set(f"{w}val", "28")
        color = rpr.find("w:color", ns)
        if color is None:
            color = ET.SubElement(rpr, f"{w}color")
        color.set(f"{w}val", "000000")

    for style in root.findall(".//w:style", ns):
        rpr = style.find("w:rPr", ns)
        if rpr is None:
            rpr = ET.SubElement(style, f"{w}rPr")
        ensure_rpr(rpr)

    for rpr in root.findall(".//w:rPr", ns):
        ensure_rpr(rpr)
        fonts = rpr.find("w:rFonts", ns)
        if fonts is not None:
            for theme_attr in ("asciiTheme", "hAnsiTheme", "eastAsiaTheme", "cstheme"):
                fonts.attrib.pop(f"{w}{theme_attr}", None)

    for run in root.findall(".//w:r", ns):
        rpr = run.find("w:rPr", ns)
        if rpr is None:
            rpr = ET.Element(f"{w}rPr")
            run.insert(0, rpr)
        ensure_rpr(rpr)

    # Document defaults.
    for tag in ("rPrDefault",):
        pass
    styles_rpr = root.find(".//w:docDefaults/w:rPrDefault/w:rPr", ns)
    if styles_rpr is not None:
        ensure_rpr(styles_rpr)

    return ET.tostring(root, encoding="utf-8", xml_declaration=True)


def build() -> Path:
    document = Document()
    configure_styles(document)
    configure_section(document)
    add_title_page(document)

    content_files = [
        ROOT / "02-title-and-front-matter.md",
        ROOT / "03-introduction.md",
        ROOT / "04-chapter-1-analysis.md",
        ROOT / "05-chapter-2-design.md",
        ROOT / "06-chapter-3-implementation.md",
        ROOT / "07-chapter-4-testing.md",
        ROOT / "08-conclusion.md",
        ROOT / "09-sources.md",
        ROOT / "13-appendices.md",
    ]
    headings = collect_headings(content_files)

    render_markdown(
        document,
        ROOT / "02-title-and-front-matter.md",
        skip_until="РЕФЕРАТ",
        stop_before="ТЕРМИНЫ И ОПРЕДЕЛЕНИЯ",
    )
    add_contents(document, headings)
    render_markdown(document, ROOT / "02-title-and-front-matter.md", skip_until="ТЕРМИНЫ И ОПРЕДЕЛЕНИЯ")
    for path in content_files[1:]:
        render_markdown(document, path)

    document.save(OUTPUT)
    force_xml_compliance(OUTPUT)
    return OUTPUT


if __name__ == "__main__":
    result = build()
    print(result)
