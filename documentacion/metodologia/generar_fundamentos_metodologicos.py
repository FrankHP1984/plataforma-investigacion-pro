from __future__ import annotations

from datetime import date
from pathlib import Path

from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.style import WD_STYLE_TYPE
from docx.enum.table import WD_CELL_VERTICAL_ALIGNMENT, WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK, WD_LINE_SPACING
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Inches, Pt, RGBColor


ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "documentacion" / "metodologia" / "FUNDAMENTOS_METODOLOGICOS_Y_CAMBIOS_RECIENTES_EPISTELARIS.docx"

BLUE = "2E74B5"
DARK_BLUE = "1F4D78"
NAVY = "17365D"
INK = "263238"
MUTED = "666666"
LIGHT_BLUE = "E8EEF5"
LIGHT_GRAY = "F2F4F7"
PALE_GREEN = "EAF4EE"
PALE_AMBER = "FFF4D6"
PALE_RED = "FCE8E6"
WHITE = "FFFFFF"


def set_cell_shading(cell, fill: str) -> None:
    tc_pr = cell._tc.get_or_add_tcPr()
    shd = tc_pr.find(qn("w:shd"))
    if shd is None:
        shd = OxmlElement("w:shd")
        tc_pr.append(shd)
    shd.set(qn("w:fill"), fill)


def set_cell_margins(cell, top=80, start=120, bottom=80, end=120) -> None:
    tc = cell._tc
    tc_pr = tc.get_or_add_tcPr()
    tc_mar = tc_pr.first_child_found_in("w:tcMar")
    if tc_mar is None:
        tc_mar = OxmlElement("w:tcMar")
        tc_pr.append(tc_mar)
    for m, v in (("top", top), ("start", start), ("bottom", bottom), ("end", end)):
        node = tc_mar.find(qn(f"w:{m}"))
        if node is None:
            node = OxmlElement(f"w:{m}")
            tc_mar.append(node)
        node.set(qn("w:w"), str(v))
        node.set(qn("w:type"), "dxa")


def set_table_geometry(table, widths_dxa: list[int], indent_dxa=120) -> None:
    total = sum(widths_dxa)
    table.autofit = False
    table.alignment = WD_TABLE_ALIGNMENT.LEFT
    tbl_pr = table._tbl.tblPr

    tbl_w = tbl_pr.find(qn("w:tblW"))
    if tbl_w is None:
        tbl_w = OxmlElement("w:tblW")
        tbl_pr.append(tbl_w)
    tbl_w.set(qn("w:w"), str(total))
    tbl_w.set(qn("w:type"), "dxa")

    tbl_ind = tbl_pr.find(qn("w:tblInd"))
    if tbl_ind is None:
        tbl_ind = OxmlElement("w:tblInd")
        tbl_pr.append(tbl_ind)
    tbl_ind.set(qn("w:w"), str(indent_dxa))
    tbl_ind.set(qn("w:type"), "dxa")

    grid = table._tbl.tblGrid
    for child in list(grid):
        grid.remove(child)
    for width in widths_dxa:
        col = OxmlElement("w:gridCol")
        col.set(qn("w:w"), str(width))
        grid.append(col)

    for row in table.rows:
        for idx, cell in enumerate(row.cells):
            width = widths_dxa[min(idx, len(widths_dxa) - 1)]
            tc_pr = cell._tc.get_or_add_tcPr()
            tc_w = tc_pr.find(qn("w:tcW"))
            if tc_w is None:
                tc_w = OxmlElement("w:tcW")
                tc_pr.append(tc_w)
            tc_w.set(qn("w:w"), str(width))
            tc_w.set(qn("w:type"), "dxa")
            cell.width = Inches(width / 1440)
            cell.vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.CENTER
            set_cell_margins(cell)


def set_repeat_table_header(row) -> None:
    tr_pr = row._tr.get_or_add_trPr()
    tbl_header = OxmlElement("w:tblHeader")
    tbl_header.set(qn("w:val"), "true")
    tr_pr.append(tbl_header)


def set_row_cant_split(row) -> None:
    tr_pr = row._tr.get_or_add_trPr()
    cant_split = OxmlElement("w:cantSplit")
    tr_pr.append(cant_split)


def create_numbering(doc: Document) -> int:
    numbering = doc.part.numbering_part.element
    abstract_ids = [int(node.get(qn("w:abstractNumId"))) for node in numbering.findall(qn("w:abstractNum"))]
    num_ids = [int(node.get(qn("w:numId"))) for node in numbering.findall(qn("w:num"))]
    abstract_id = max(abstract_ids, default=0) + 1
    num_id = max(num_ids, default=0) + 1

    abstract = OxmlElement("w:abstractNum")
    abstract.set(qn("w:abstractNumId"), str(abstract_id))
    nsid = OxmlElement("w:nsid")
    nsid.set(qn("w:val"), f"{abstract_id:08X}")
    abstract.append(nsid)
    multi = OxmlElement("w:multiLevelType")
    multi.set(qn("w:val"), "singleLevel")
    abstract.append(multi)
    lvl = OxmlElement("w:lvl")
    lvl.set(qn("w:ilvl"), "0")
    for tag, value in (("start", "1"), ("numFmt", "decimal"), ("lvlText", "%1."), ("lvlJc", "left")):
        node = OxmlElement(f"w:{tag}")
        node.set(qn("w:val"), value)
        lvl.append(node)
    suffix = OxmlElement("w:suff")
    suffix.set(qn("w:val"), "tab")
    lvl.append(suffix)
    p_pr = OxmlElement("w:pPr")
    tabs = OxmlElement("w:tabs")
    tab = OxmlElement("w:tab")
    tab.set(qn("w:val"), "num")
    tab.set(qn("w:pos"), "720")
    tabs.append(tab)
    p_pr.append(tabs)
    ind = OxmlElement("w:ind")
    ind.set(qn("w:left"), "720")
    ind.set(qn("w:hanging"), "360")
    p_pr.append(ind)
    lvl.append(p_pr)
    abstract.append(lvl)
    first_num = numbering.find(qn("w:num"))
    if first_num is None:
        numbering.append(abstract)
    else:
        numbering.insert(list(numbering).index(first_num), abstract)

    num = OxmlElement("w:num")
    num.set(qn("w:numId"), str(num_id))
    abstract_ref = OxmlElement("w:abstractNumId")
    abstract_ref.set(qn("w:val"), str(abstract_id))
    num.append(abstract_ref)
    lvl_override = OxmlElement("w:lvlOverride")
    lvl_override.set(qn("w:ilvl"), "0")
    start_override = OxmlElement("w:startOverride")
    start_override.set(qn("w:val"), "1")
    lvl_override.append(start_override)
    num.append(lvl_override)
    numbering.append(num)
    return num_id


def apply_numbering(paragraph, num_id: int) -> None:
    p_pr = paragraph._p.get_or_add_pPr()
    num_pr = OxmlElement("w:numPr")
    ilvl = OxmlElement("w:ilvl")
    ilvl.set(qn("w:val"), "0")
    num_id_node = OxmlElement("w:numId")
    num_id_node.set(qn("w:val"), str(num_id))
    num_pr.append(ilvl)
    num_pr.append(num_id_node)
    p_pr.append(num_pr)


def add_page_number(paragraph) -> None:
    paragraph.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    run = paragraph.add_run("Página ")
    run.font.size = Pt(9)
    run.font.color.rgb = RGBColor.from_string(MUTED)
    fld_char1 = OxmlElement("w:fldChar")
    fld_char1.set(qn("w:fldCharType"), "begin")
    instr = OxmlElement("w:instrText")
    instr.set(qn("xml:space"), "preserve")
    instr.text = " PAGE "
    fld_char2 = OxmlElement("w:fldChar")
    fld_char2.set(qn("w:fldCharType"), "end")
    run._r.append(fld_char1)
    run._r.append(instr)
    run._r.append(fld_char2)


def configure_document(doc: Document) -> None:
    section = doc.sections[0]
    section.page_width = Inches(8.5)
    section.page_height = Inches(11)
    section.top_margin = Inches(1)
    section.bottom_margin = Inches(1)
    section.left_margin = Inches(1)
    section.right_margin = Inches(1)
    section.header_distance = Inches(0.492)
    section.footer_distance = Inches(0.492)

    styles = doc.styles
    normal = styles["Normal"]
    normal.font.name = "Calibri"
    normal.font.size = Pt(11)
    normal.font.color.rgb = RGBColor.from_string(INK)
    normal.paragraph_format.space_before = Pt(0)
    normal.paragraph_format.space_after = Pt(6)
    normal.paragraph_format.line_spacing = 1.25

    for name, size, color, before, after in (
        ("Title", 28, NAVY, 0, 10),
        ("Subtitle", 13.5, MUTED, 0, 18),
        ("Heading 1", 16, BLUE, 18, 10),
        ("Heading 2", 13, BLUE, 14, 7),
        ("Heading 3", 12, DARK_BLUE, 10, 5),
    ):
        style = styles[name]
        style.font.name = "Calibri"
        style.font.size = Pt(size)
        style.font.color.rgb = RGBColor.from_string(color)
        style.font.bold = name != "Subtitle"
        style.paragraph_format.space_before = Pt(before)
        style.paragraph_format.space_after = Pt(after)
        style.paragraph_format.keep_with_next = name.startswith("Heading")

    for name in ("List Bullet", "List Number"):
        style = styles[name]
        style.font.name = "Calibri"
        style.font.size = Pt(11)
        style.paragraph_format.left_indent = Inches(0.375)
        style.paragraph_format.first_line_indent = Inches(-0.188)
        style.paragraph_format.space_after = Pt(4)
        style.paragraph_format.line_spacing = 1.25

    if "Lead Callout" not in styles:
        style = styles.add_style("Lead Callout", WD_STYLE_TYPE.PARAGRAPH)
        style.base_style = normal
        style.font.name = "Calibri"
        style.font.size = Pt(11)
        style.font.bold = True
        style.font.color.rgb = RGBColor.from_string(NAVY)
        style.paragraph_format.left_indent = Inches(0.18)
        style.paragraph_format.right_indent = Inches(0.18)
        style.paragraph_format.space_before = Pt(6)
        style.paragraph_format.space_after = Pt(10)
        style.paragraph_format.line_spacing = 1.25

    header_p = section.header.paragraphs[0]
    header_p.text = "EPISTELARIS  |  FUNDAMENTOS METODOLÓGICOS"
    header_p.alignment = WD_ALIGN_PARAGRAPH.LEFT
    header_p.paragraph_format.space_after = Pt(0)
    for run in header_p.runs:
        run.font.name = "Calibri"
        run.font.size = Pt(8.5)
        run.font.bold = True
        run.font.color.rgb = RGBColor.from_string(MUTED)

    footer_p = section.footer.paragraphs[0]
    add_page_number(footer_p)


def add_rule(paragraph, color="D7DBE2", size="8") -> None:
    p_pr = paragraph._p.get_or_add_pPr()
    p_bdr = OxmlElement("w:pBdr")
    bottom = OxmlElement("w:bottom")
    bottom.set(qn("w:val"), "single")
    bottom.set(qn("w:sz"), size)
    bottom.set(qn("w:space"), "1")
    bottom.set(qn("w:color"), color)
    p_bdr.append(bottom)
    p_pr.append(p_bdr)


def add_title_page(doc: Document) -> None:
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(80)
    p.paragraph_format.space_after = Pt(12)
    r = p.add_run("DOCUMENTO BASE")
    r.font.name = "Calibri"
    r.font.size = Pt(11)
    r.font.bold = True
    r.font.color.rgb = RGBColor.from_string(BLUE)
    r.font.all_caps = True

    title = doc.add_paragraph(style="Title")
    title.add_run("Fundamentos metodológicos y cambios recientes de Epistelaris")

    subtitle = doc.add_paragraph(style="Subtitle")
    subtitle.add_run("Base razonada para la futura guía metodológica del proyecto")

    rule = doc.add_paragraph()
    rule.paragraph_format.space_after = Pt(24)
    add_rule(rule, BLUE, "12")

    meta = doc.add_table(rows=5, cols=2)
    meta.style = "Table Grid"
    set_repeat_table_header(meta.rows[0])
    rows = [
        ("Ventana analizada", "3 y 4 de agosto de 2026"),
        ("Corte de código", "Commits hasta c9fdbd7; árbol de trabajo no incluido"),
        ("Alcance", "Investigación, diseños, medición, análisis y MCP"),
        ("Exclusiones", "Equipos, colaboradores, organizaciones y gestión de grupos"),
        ("Estado", "Documento base para revisión y evolución metodológica"),
    ]
    for i, (label, value) in enumerate(rows):
        meta.cell(i, 0).text = label
        meta.cell(i, 1).text = value
        set_cell_shading(meta.cell(i, 0), LIGHT_BLUE)
        for run in meta.cell(i, 0).paragraphs[0].runs:
            run.bold = True
            run.font.color.rgb = RGBColor.from_string(NAVY)
    set_table_geometry(meta, [2200, 7160])

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(36)
    p.paragraph_format.space_after = Pt(0)
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = p.add_run("Preparado el 4 de agosto de 2026")
    r.font.size = Pt(10)
    r.font.italic = True
    r.font.color.rgb = RGBColor.from_string(MUTED)
    p.add_run().add_break(WD_BREAK.PAGE)


def add_heading(doc, text, level=1):
    return doc.add_heading(text, level=level)


def add_para(doc, text, bold_lead: str | None = None, style=None):
    p = doc.add_paragraph(style=style)
    if bold_lead and text.startswith(bold_lead):
        r1 = p.add_run(bold_lead)
        r1.bold = True
        p.add_run(text[len(bold_lead):])
    else:
        p.add_run(text)
    return p


def add_bullets(doc, items):
    for item in items:
        add_para(doc, item, style="List Bullet")


def add_numbered(doc, items):
    num_id = create_numbering(doc)
    for item in items:
        p = add_para(doc, item)
        # Named override for long (10+ item) sequences: 0.5 in text indent keeps
        # two-digit markers separated from the item text.
        p.paragraph_format.left_indent = Inches(0.5)
        p.paragraph_format.first_line_indent = Inches(-0.25)
        p.paragraph_format.space_after = Pt(4)
        p.paragraph_format.line_spacing = 1.25
        apply_numbering(p, num_id)


def add_callout(doc, label, text, fill=LIGHT_BLUE):
    table = doc.add_table(rows=1, cols=1)
    table.style = "Table Grid"
    set_repeat_table_header(table.rows[0])
    cell = table.cell(0, 0)
    set_cell_shading(cell, fill)
    p = cell.paragraphs[0]
    p.style = doc.styles["Lead Callout"]
    r = p.add_run(label + ": ")
    r.bold = True
    p.add_run(text)
    set_table_geometry(table, [9360])
    doc.add_paragraph().paragraph_format.space_after = Pt(0)


def add_table(doc, headers, rows, widths, header_fill=LIGHT_BLUE, small=False):
    table = doc.add_table(rows=1, cols=len(headers))
    table.style = "Table Grid"
    set_repeat_table_header(table.rows[0])
    set_row_cant_split(table.rows[0])
    for idx, h in enumerate(headers):
        cell = table.cell(0, idx)
        cell.text = h
        set_cell_shading(cell, header_fill)
        for run in cell.paragraphs[0].runs:
            run.bold = True
            run.font.color.rgb = RGBColor.from_string(NAVY)
            if small:
                run.font.size = Pt(9)
    for row in rows:
        cells = table.add_row().cells
        set_row_cant_split(table.rows[-1])
        for idx, value in enumerate(row):
            cells[idx].text = str(value)
            for p in cells[idx].paragraphs:
                p.paragraph_format.space_after = Pt(2)
                p.paragraph_format.line_spacing = 1.1
                for run in p.runs:
                    run.font.size = Pt(9 if small else 9.5)
    set_table_geometry(table, widths)
    doc.add_paragraph().paragraph_format.space_after = Pt(0)
    return table


def build() -> Path:
    doc = Document()
    configure_document(doc)
    add_title_page(doc)

    add_heading(doc, "1. Propósito y conclusión ejecutiva", 1)
    add_para(doc, "Este documento explica qué cambió en Epistelaris durante el 3 y el 4 de agosto de 2026, por qué se tomaron esas decisiones y qué filosofía metodológica las conecta. No es un inventario de pantallas ni una certificación científica. Es una base argumentada para redactar una guía metodológica del proyecto y para revisar futuras evoluciones con criterios consistentes.")
    add_callout(doc, "Conclusión central", "Epistelaris evoluciona desde una plataforma que permite configurar experimentos hacia un sistema de apoyo que hace explícita la cadena entre pregunta científica, diseño operativo, medición, ejecución y análisis. Su función es imponer coherencia y advertir límites; no sustituir el protocolo, el juicio experto, la revisión ética ni el análisis estadístico completo.")
    add_bullets(doc, [
        "El diseño deja de tratarse como una etiqueta aislada y pasa a entenderse como una estrategia operativa dominante.",
        "Las fases incorporan semántica explícita para distinguir función de medición, equivalencia analítica y precedencia.",
        "Los diseños mixtos y factoriales separan dimensiones que antes podían confundirse: brazo, condición repetida y momento.",
        "La plataforma prefiere validación preventiva, reproducibilidad e inmutabilidad de estructuras con significado científico.",
        "Los resultados integrados se etiquetan con honestidad: descriptivos cuando no existe un modelo inferencial validado.",
        "El MCP se concibe como copiloto metodológico gobernado por recursos, prompts, herramientas y límites explícitos.",
    ])

    add_heading(doc, "2. Alcance, fuentes y criterio de evidencia", 1)
    add_para(doc, "La reconstrucción se basa en cuatro capas de evidencia, ordenadas de mayor a menor fuerza:")
    add_numbered(doc, [
        "Código y pruebas incluidos en los commits del 3 y 4 de agosto.",
        "Guías metodológicas expuestas por el propio servidor MCP y mensajes de validación del backend.",
        "Conversación aportada por el usuario sobre el fallo de conexión OAuth y su despliegue.",
        "Interpretación metodológica de conjunto, identificada como tal y contrastada con estándares externos.",
    ])
    add_para(doc, "Se han excluido deliberadamente los cambios de equipos de investigación, colaboradores, catálogo de organizaciones y gestión de grupos. También se excluyen los cambios no confirmados del árbol de trabajo: el documento no atribuye a un commit ninguna modificación todavía sin registrar.")

    add_heading(doc, "2.1 Commits incluidos", 2)
    add_table(doc,
              ["Fecha", "Commit", "Cambio considerado", "Razón de inclusión"],
              [
                  ("03-08", "bfa154b", "Avisos exactos de fases y retención longitudinal", "Calidad preventiva y seguimiento de pérdidas"),
                  ("04-08", "b81bee9", "Flujo metodológico, guía de protocolo y auditoría MCP", "Cambio de filosofía del producto"),
                  ("04-08", "8992541", "Semántica de medición en fases", "Trazabilidad temporal y comparación"),
                  ("04-08", "3dd9f47", "Diseño mixto entre e intra-sujeto", "Composición explícita de dimensiones"),
                  ("04-08", "7e358c4", "Factorial 2x2", "Primera capacidad factorial"),
                  ("04-08", "615a4a3", "Factorial general de 2-4 factores", "Generalización del dominio"),
                  ("04-08", "c9fdbd7", "Descubrimiento OAuth compatible", "Acceso efectivo al MCP"),
              ], [1150, 1250, 3300, 3660], small=True)
    add_para(doc, "Quedan fuera 79fdcd3 (registro de filtros de autenticación y favicon), 11c9c30 (SEO), d4b304d (organizaciones) y a09f9a2 (colaboradores), porque no aportan decisiones metodológicas dentro del alcance solicitado.")

    add_heading(doc, "3. Filosofía metodológica que emerge", 1)
    principles = [
        ("3.1 La plataforma como barandilla, no como autoridad científica", "El sistema debe impedir configuraciones imposibles, revelar incoherencias y guiar decisiones, pero nunca convertir una validación técnica en aprobación ética, legal, regulatoria o estadística. De ahí el término VERDE METODOLÓGICO: significa ausencia de bloqueos detectados en la evidencia disponible, no certificación."),
        ("3.2 Trazabilidad antes que automatización", "La regla central es preservar la cadena pregunta -> hipótesis -> desenlace -> variable/pregunta -> diseño -> muestra -> análisis. Automatizar la creación sin esa cadena produciría estudios operativamente válidos pero científicamente opacos."),
        ("3.3 Estrategia operativa en vez de taxonomía rígida", "DesignType indica qué reglas ejecuta Epistelaris. No pretende describir todas las dimensiones científicas de un protocolo. Un estudio puede ser entre sujetos y longitudinal en lenguaje metodológico, pero representarse como BETWEEN_SUBJECTS con fases temporales."),
        ("3.4 Semántica explícita en vez de convenciones de nombre", "El nombre 'Mes 6' ayuda a una persona, pero no basta para validar dependencias ni alinear mediciones entre brazos. measurementRole, measurementKey y prerequisitePhaseIds convierten convenciones implícitas en datos verificables."),
        ("3.5 Separación de dimensiones ortogonales", "Brazo asignado, condición repetida y momento de medición no son lo mismo. Los diseños mixtos y factoriales se modelan separando esos ejes para evitar que una única lista de fases tenga que cargar con significados incompatibles."),
        ("3.6 Reproducibilidad e identidad estable", "Semillas reproducibles, códigos estables, producto cartesiano determinista e inmutabilidad de la estructura factorial protegen el significado de las respuestas. Cambiar una estructura ya usada debe implicar un nuevo borrador, no reinterpretar datos existentes."),
        ("3.7 Honestidad analítica", "Cuando la plataforma calcula medias por celda o diferencias de diferencias, las presenta como descriptivos. No las denomina ANOVA, modelo mixto o inferencia confirmatoria si no implementa sus supuestos, estimación, incertidumbre y tratamiento de datos faltantes."),
        ("3.8 Una regla, varias superficies coherentes", "Backend, interfaz y MCP deben expresar la misma regla. La guía documenta la intención, el frontend avisa antes y el backend conserva la autoridad final. Las pruebas verifican los recorridos críticos."),
    ]
    for heading, text in principles:
        add_heading(doc, heading, 2)
        add_para(doc, text)

    add_heading(doc, "4. Qué cambió y por qué", 1)
    add_heading(doc, "4.1 Avisos preventivos y retención por oleada (bfa154b)", 2)
    add_para(doc, "Qué cambió. El frontend pasó de comprobar mínimos a exigir el cardinal exacto en PRETEST_POSTTEST y CROSS_SECTIONAL. Además, el panel longitudinal calcula cuántas inscripciones respondieron al menos una pregunta en cada oleada y su porcentaje respecto de la primera.")
    add_para(doc, "Por qué. Una regla que solo aparece al activar llega demasiado tarde: el investigador ya ha invertido esfuerzo en una estructura inválida. Mostrar retención por ola hace visible la attrition, una amenaza central de los estudios longitudinales.")
    add_para(doc, "Criterio metodológico. Prevenir antes de rechazar y convertir una amenaza conocida en una señal observable. El indicador es descriptivo y usa como denominador la primera oleada; no sustituye un análisis de pérdidas, sus motivos ni su posible sesgo.")

    add_heading(doc, "4.2 Flujo de protocolo, auditoría y puertas de calidad (b81bee9)", 2)
    add_para(doc, "Qué cambió. Se añadió una guía de protocolo completa, un prompt de diseño por entrevista y un prompt de auditoría no destructiva. El MCP debe leer la guía de protocolo y la guía de diseños antes de crear; pregunta por bloques, marca PENDIENTE lo desconocido, genera una ficha de 16 apartados y aplica un semáforo ROJO/ÁMBAR/VERDE METODOLÓGICO.")
    add_para(doc, "Por qué. El problema no era solo seleccionar un enum correcto, sino evitar que la automatización rellenase campos sin justificar hipótesis, desenlaces, muestra, medición, análisis, ética, datos y transparencia.")
    add_para(doc, "Decisiones de seguridad y gobernanza. La auditoría es de solo lectura; el contenido del investigador se encierra como dato no confiable; no se inventan decisiones; activar exige una confirmación separada y revisión humana cuando corresponda. También se unificó la creación de inscripciones para que las reglas del diseño se apliquen igual en altas directas e invitaciones y no diverjan por el canal de entrada.")

    add_heading(doc, "4.3 Semántica de fases y dependencias ejecutables (8992541)", 2)
    add_para(doc, "Qué cambió. Phase incorporó measurementRole, measurementKey y una relación explícita de prerrequisitos. measurementRole clasifica BASELINE, POST_INTERVENTION, FOLLOW_UP, INTERMEDIATE u OTHER. measurementKey alinea fases equivalentes. Los prerrequisitos bloquean el acceso hasta completar fases previas.")
    add_para(doc, "Por qué. Fechas, orden y nombres contestan preguntas distintas. La fecha dice si una fase está abierta; el prerrequisito, si el participante ha completado lo necesario; measurementKey, qué fases representan el mismo momento analítico. Usar un solo campo para las tres funciones generaba ambigüedad.")
    add_para(doc, "Implicación analítica. Las comparaciones entre brazos se agrupan por measurementKey y por equivalencia de pregunta. Para que esa comparación sea válida operativamente, las preguntas deben conservar tipo, orden y texto idénticos. Esto mejora la alineación de datos, pero no garantiza por sí solo invariancia de medida ni equivalencia psicométrica.")

    add_heading(doc, "4.4 Diseño mixto: brazo, condición y momento (3dd9f47)", 2)
    add_para(doc, "Qué cambió. Se añadió MIXED_SUBJECTS con un factor entre sujetos, un factor intra-sujeto y eventos que combinan fase por condición. La secuencia repetida puede generarse con FIXED, LATIN_SQUARE o WILLIAMS, usando una semilla. El balance se realiza por separado dentro de cada brazo.")
    add_para(doc, "Por qué. El modelo anterior obligaba a escoger entre asignación entre sujetos y secuencia intra-sujeto. Un protocolo que necesita ambas no puede describirse con una sola estrategia. La nueva estructura compone explícitamente las dos dimensiones y mantiene las fases como eje temporal.")
    add_para(doc, "Límite deliberado. El análisis integrado entrega descriptivos por celda y, cuando existe una matriz completa 2x2, una diferencia de diferencias. La inferencia requiere un modelo mixto validado fuera de la plataforma.")

    add_heading(doc, "4.5 De un factorial 2x2 a un factorial general (7e358c4 -> 615a4a3)", 2)
    add_para(doc, "Qué cambió. La primera implementación creó FACTORIAL_2X2. Menos de una hora después se sustituyó por FACTORIAL general: de dos a cuatro factores, de dos a seis niveles por factor y un máximo de 36 celdas. La plataforma genera el producto cartesiano, asigna códigos estables y conserva una semilla para resolver empates de forma reproducible.")
    add_para(doc, "Por qué. Un 2x2 es un caso particular, no un concepto de dominio independiente. Mantener DTO, reglas y análisis específicos habría duplicado lógica para 2x3, 3x2 o 2x2x2. La generalización representa directamente factores, niveles y celdas, y limita la explosión combinatoria a una escala operable.")
    add_para(doc, "Protección del significado. La estructura factorial es inmutable una vez creada: para cambiarla se debe crear un nuevo borrador. Esta restricción evita que respuestas históricas cambien de interpretación tras una edición.")
    add_para(doc, "Límite deliberado. El sistema ofrece medias de celda, medias marginales y una medida descriptiva de no aditividad. No sustituye el ANOVA factorial o el modelo lineal preregistrado, ni controla automáticamente multiplicidad, supuestos, incertidumbre o datos faltantes.")

    add_heading(doc, "4.6 Compatibilidad OAuth del MCP (c9fdbd7)", 2)
    add_para(doc, "Qué cambió. Las respuestas 401 de /mcp incorporan WWW-Authenticate con resource_metadata; la metadata de recurso protegido se publica tanto en la ruta raíz como en la ruta específica /mcp; los errores usan UTF-8; y se añadieron pruebas del descubrimiento que realiza un cliente MCP.")
    add_para(doc, "Por qué. Según la conversación aportada, el servidor estaba activo, pero Claude no podía descubrir correctamente el flujo OAuth. Sin el desafío y la ruta de metadata esperados, la conexión fallaba antes de invocar cualquier herramienta metodológica.")
    add_para(doc, "Relación con la investigación. No cambia el método científico ni el dominio; asegura que el copiloto pueda acceder a las guías y herramientas. Es infraestructura habilitadora y debe evaluarse con pruebas de protocolo extremo a extremo, no solo con pruebas internas del backend.")

    add_heading(doc, "5. Modelo conceptual recomendado para la guía", 1)
    add_callout(doc, "Regla de interpretación", "DesignType selecciona la estrategia operativa dominante; las fases expresan calendario y contenido; los factores y niveles expresan condiciones manipuladas; las dependencias expresan precedencia; el protocolo externo conserva lo que Epistelaris no representa.", fill=PALE_GREEN)
    add_table(doc,
              ["Concepto", "Pregunta que responde", "Representación"],
              [
                  ("Estrategia operativa", "¿Qué reglas de ejecución dominan?", "DesignType"),
                  ("Momento de medición", "¿Cuándo y para qué se mide?", "Phase + measurementRole/key"),
                  ("Precedencia", "¿Qué debe completarse antes?", "prerequisitePhaseIds"),
                  ("Condición manipulada", "¿Qué exposición se asigna o repite?", "Factor + FactorLevel"),
                  ("Unidad ejecutable mixta", "¿Qué combinación debe recorrer la persona?", "StudyEvent = fase x condición"),
                  ("Estructura factorial", "¿Qué combinación de niveles define la celda?", "Producto cartesiano de factores"),
                  ("Protocolo completo", "¿Por qué, para quién y cómo se interpreta?", "Documento externo versionado"),
              ], [2200, 3300, 3860], small=True)

    add_heading(doc, "6. Estándares y tradiciones metodológicas detrás de las decisiones", 1)
    add_para(doc, "Las fuentes no se aplican como una lista universal ni como certificación. Se usan según el tipo de estudio y el momento del ciclo de investigación. La guía debe distinguir estándares de planificación, de reporte, de ética y de protección de datos.")
    add_table(doc,
              ["Marco", "Aporta", "Traducción en Epistelaris"],
              [
                  ("SPIRIT 2025", "Contenido mínimo y transparencia del protocolo de ensayos aleatorizados", "Ficha metodológica, versión, desenlaces, asignación, análisis y enmiendas"),
                  ("CONSORT 2025", "Reporte completo del diseño, análisis e itinerario de participantes", "Flujo de participantes, asignación, pérdidas y límites interpretativos"),
                  ("STROBE", "Reporte de cohortes, casos-controles y transversales", "Selección, variables, sesgos, tamaño, confusión, datos faltantes y sensibilidad"),
                  ("ICH E9(R1)", "Alineación entre objetivo, estimando, eventos intercurrentes y sensibilidad", "Efecto de interés, estrategia ante abandono/cambio y análisis coherente"),
                  ("Helsinki 2024", "Principios éticos para investigación médica con participantes humanos", "Revisión competente, riesgos, consentimiento, privacidad y deberes humanos"),
                  ("NIH rigor y reproducibilidad", "Diseño, ejecución, análisis e informe robustos y no sesgados", "Puertas de calidad, trazabilidad, piloto, supuestos y transparencia"),
                  ("OSF preregistro", "Registro fechado del plan antes de datos o análisis", "Congelar hipótesis, exclusiones, desenlaces, modelos y documentar cambios"),
                  ("AAPOR", "Calidad, ética y transparencia en encuestas", "Preguntas claras, muestreo, no sesgo, divulgación suficiente y uso apropiado"),
                  ("RGPD / Comisión Europea", "Finalidad, licitud, transparencia, minimización y exactitud", "Recoger solo datos necesarios y definir propósito, acceso, conservación y uso"),
                  ("NIH DMS / FAIR", "Planificar gestión y compartición responsable de datos", "Plan externo, repositorio adecuado, privacidad, metadatos y reutilización"),
              ], [1750, 3450, 4160], small=True)
    add_para(doc, "Advertencia editorial: STROBE es una guía de reporte y no debe presentarse como instrumento de puntuación de calidad. SPIRIT/CONSORT se aplican a ensayos aleatorizados; ICH E9(R1) es especialmente relevante en investigación clínica regulada. En otros ámbitos deben añadirse los estándares disciplinares pertinentes.")

    add_heading(doc, "7. Flujo metodológico propuesto para la futura guía", 1)
    add_para(doc, "La guía metodológica puede organizarse como un recorrido con puertas. Cada puerta debe indicar: decisión requerida, evidencia mínima, qué guarda la plataforma, qué queda fuera, responsable y condición de bloqueo.")
    stages = [
        "Finalidad y estado: pregunta, laguna, objetivo, disciplina, carácter confirmatorio/exploratorio/piloto y estado de los datos.",
        "Hipótesis y efecto de interés: población, condición o exposición, comparador, desenlace, métrica, momento y relevancia práctica.",
        "Diseño: estrategia operativa dominante, dimensiones entre/intra-sujeto, temporalidad, comparador y amenazas principales.",
        "Participantes y muestra: población fuente/objetivo, elegibilidad, reclutamiento, muestreo, vulnerabilidad, potencia o precisión y pérdidas.",
        "Asignación y procedimiento: secuencia, ocultación, cegamiento, aplicación, adherencia, contaminación, daños y reglas de parada.",
        "Variables e instrumentos: definición operacional, validez, fiabilidad, permisos, puntuación, comparabilidad y mapeo a preguntas.",
        "Ejecución temporal: roles y claves de medición, dependencias, ventanas, eventos y contrabalanceo.",
        "Calidad y datos faltantes: rangos, duplicados, exclusiones, outliers, abandono, desviaciones, prevención y sensibilidad.",
        "Análisis: población analítica, estimación, incertidumbre, supuestos, multiplicidad, subgrupos, software y robustez.",
        "Ética y protección de datos: revisión, riesgos, voluntariedad, retirada, privacidad, base jurídica, minimización y conservación.",
        "Transparencia y reproducibilidad: protocolo versionado, preregistro, enmiendas, diccionario, código, financiación, conflictos y difusión.",
        "Mapeo, semáforo y confirmación: separar protocolo externo de campos Epistelaris; identificar pendientes; no activar con bloqueos rojos.",
    ]
    add_numbered(doc, stages)

    add_heading(doc, "8. Límites que la guía debe declarar sin ambigüedad", 1)
    add_table(doc,
              ["Capacidad", "Sí ofrece", "No permite afirmar"],
              [
                  ("Validación", "Coherencia estructural y reglas ejecutables", "Validez científica integral"),
                  ("Consentimiento", "Texto y aceptación en el flujo", "Consentimiento electrónico regulado"),
                  ("Asignación", "Mecanismos internos según el diseño", "Ocultación o garantía CONSORT/SPIRIT por defecto"),
                  ("Contrabalanceo", "Rotación simple o secuencias formales en mixtos", "Ausencia automática de arrastre o sesgo de orden"),
                  ("Estadísticas", "Descriptivos y algunas comparaciones integradas", "Plan inferencial completo y reproducible"),
                  ("Intervención", "Recogida de mediciones", "Administración, fidelidad, seguridad o reglas de parada"),
                  ("Datos", "Estructuras operativas y exportación", "Plan institucional de gestión, archivo o compartición"),
                  ("Semáforo", "Estado razonado según evidencia disponible", "Aprobación ética, legal, regulatoria o profesional"),
              ], [1600, 3550, 4210], small=True)

    add_heading(doc, "9. Decisiones pendientes y riesgos de evolución", 1)
    add_bullets(doc, [
        "Versionado del protocolo: Epistelaris aún necesita una referencia estable al documento metodológico externo y a sus enmiendas.",
        "Inferencia avanzada: definir si se integrarán modelos mixtos y factoriales o si el producto se mantendrá como capa descriptiva y de exportación.",
        "Medición comparable: measurementKey requiere controles adicionales sobre instrumento, puntuación, idioma y equivalencia psicométrica.",
        "Datos faltantes y pérdidas: la retención visible debe complementarse con motivos, patrones de ausencia y población analítica.",
        "Diseños complejos: clústeres, stepped-wedge, adaptativos, no inferioridad y observacionales causales exigen modelos específicos; no deben forzarse en los siete DesignType actuales.",
        "Sincronización documental: toda modificación de un validador debe actualizar simultáneamente guía MCP, interfaz, mensajes y pruebas.",
        "Pruebas de integración MCP: el caso OAuth muestra que una suite interna verde no sustituye una prueba real de descubrimiento, autorización e invocación desde el cliente objetivo.",
    ])
    add_callout(doc, "Criterio de priorización", "Una nueva capacidad debe introducirse cuando haga verificable una decisión metodológica real o evite una interpretación errónea. No debe añadirse solo para ampliar la taxonomía ni para simular una sofisticación estadística que el producto no puede sostener.", fill=PALE_AMBER)

    add_heading(doc, "10. Recomendaciones para redactar la guía metodológica definitiva", 1)
    add_bullets(doc, [
        "Escribir para decisiones, no para pantallas: cada sección debe empezar por la pregunta metodológica que resuelve.",
        "Separar norma, recomendación y capacidad técnica. No todo estándar aplica a todo estudio y no toda función implica cumplimiento.",
        "Incluir ejemplos completos de transversal, longitudinal de una cohorte, entre-sujetos con seguimientos, mixto y factorial.",
        "Usar siempre el patrón 'por qué importa -> qué decidir -> qué registrar -> qué valida Epistelaris -> qué queda fuera'.",
        "Mantener un registro de decisiones y una fecha de vigencia; revisar la guía al cambiar validadores, análisis o estándares citados.",
        "Añadir checklists de activación y auditoría, pero evitar puntuaciones numéricas arbitrarias que oculten bloqueos críticos.",
        "Conservar mensajes de limitación junto a los resultados, no solo en un apéndice, para reducir sobreinterpretación.",
    ])

    add_heading(doc, "11. Matriz de trazabilidad de decisiones", 1)
    add_table(doc,
              ["Decisión", "Evidencia principal", "Justificación"],
              [
                  ("DesignType es operativo", "Guía de diseños + prompt disenar_experimento", "Evita falsos dilemas entre diseño entre-sujetos y temporalidad"),
                  ("Puertas antes de escribir", "ResearchProtocolAuditPrompt + guía de protocolo", "Reduce automatización de decisiones no justificadas"),
                  ("Semántica explícita de fases", "Phase, MeasurementRole, PhaseValidator", "Separa momento, equivalencia y precedencia"),
                  ("Mixto como composición", "MixedDesignService + StudyEvent", "Representa brazo x condición x momento"),
                  ("Factorial general", "FactorialDesignService + migración V9", "Modela el concepto general y limita explosión a 36 celdas"),
                  ("Estructura inmutable", "FactorialDesignService", "Protege el significado histórico de las respuestas"),
                  ("Análisis descriptivo honesto", "StatsService y mensajes DTO", "No confunde resúmenes con inferencia confirmatoria"),
                  ("Validación en varias capas", "Frontend, backend, MCP y pruebas", "Previene tarde, explica antes y mantiene autoridad final"),
                  ("OAuth descubrible", "c9fdbd7 + conversación aportada", "Permite que el cliente alcance realmente el MCP"),
              ], [2550, 3100, 3710], small=True)

    add_heading(doc, "12. Fuentes consultadas", 1)
    add_heading(doc, "12.1 Evidencia interna", 2)
    add_bullets(doc, [
        "Git: commits bfa154b, b81bee9, 8992541, 3dd9f47, 7e358c4, 615a4a3 y c9fdbd7.",
        "backend/src/main/resources/docs/GUIA-DISENOS-EXPERIMENTALES.md.",
        "backend/src/main/resources/docs/GUIA-PROTOCOLO-INVESTIGACION.md.",
        "ANALISIS_MODELO_DISENOS_Y_ASIGNACION.md.",
        "Conversación aportada: diagnóstico, implementación y despliegue de la compatibilidad OAuth del MCP.",
        "Modelos, servicios, validadores y pruebas asociados a fases, diseños mixtos, factoriales, estadísticas y OAuth.",
    ])
    add_heading(doc, "12.2 Referencias externas verificadas", 2)
    sources = [
        "SPIRIT-CONSORT Group. SPIRIT 2025 y CONSORT 2025. https://www.consort-spirit.org/",
        "STROBE Initiative. Statement y checklists para estudios observacionales. https://www.strobe-statement.org/",
        "World Medical Association. Declaration of Helsinki, versión oficial 2024. https://www.wma.net/what-we-do/medical-ethics/declaration-of-helsinki/",
        "European Medicines Agency. ICH E9(R1): estimands and sensitivity analysis. https://www.ema.europa.eu/en/ich-e9-statistical-principles-clinical-trials-scientific-guideline",
        "NIH. Enhancing Reproducibility through Rigor and Transparency. https://grants.nih.gov/policy-and-compliance/policy-topics/reproducibility",
        "OSF Support. Registrations & Preregistrations. https://help.osf.io/article/330-welcome-to-registrations",
        "AAPOR. Standards and Ethics; Best Practices for Survey Research. https://aapor.org/standards-and-ethics/",
        "Comisión Europea. Principios RGPD y minimización de datos. https://commission.europa.eu/law/law-topic/data-protection/rules-business-and-organisations/principles-gdpr/overview-principles/what-data-can-we-process-and-under-which-conditions_en",
        "NIH. Data Management & Sharing Policy. https://www.grants.nih.gov/policy-and-compliance/policy-topics/sharing-policies/dms/policy-overview",
        "APA Style. Journal Article Reporting Standards. https://apastyle.apa.org/jars",
    ]
    add_bullets(doc, sources)
    add_para(doc, "Referencias externas comprobadas el 4 de agosto de 2026. Deben revisarse cuando cambie la guía definitiva o antes de afirmar cumplimiento en un contexto disciplinar o regulado.")

    add_heading(doc, "13. Nota de cierre", 1)
    add_para(doc, "El valor metodológico de Epistelaris no reside en ofrecer más tipos de diseño, sino en conservar el significado de las decisiones a lo largo de todo el ciclo: desde la pregunta hasta la interpretación. Los cambios recientes apuntan en esa dirección. La futura guía debe hacer esa filosofía visible, repetible y revisable.")

    doc.core_properties.title = "Fundamentos metodológicos y cambios recientes de Epistelaris"
    doc.core_properties.subject = "Base para la guía metodológica del proyecto"
    doc.core_properties.author = "Epistelaris"
    doc.core_properties.keywords = "metodología, investigación, Epistelaris, MCP, diseño experimental"
    doc.core_properties.comments = "Generado a partir de commits del 3 y 4 de agosto de 2026 y fuentes metodológicas verificadas."

    OUT.parent.mkdir(parents=True, exist_ok=True)
    doc.save(OUT)
    return OUT


if __name__ == "__main__":
    print(build())
