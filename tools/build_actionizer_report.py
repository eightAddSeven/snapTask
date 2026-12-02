from pathlib import Path
from datetime import date

from PIL import Image
from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.style import WD_STYLE_TYPE
from docx.enum.table import WD_CELL_VERTICAL_ALIGNMENT, WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK, WD_LINE_SPACING
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Inches, Pt, RGBColor


ROOT = Path(r"D:\A-androidkaifa\application")
OUT_DIR = ROOT / "docs"
WORK_DIR = OUT_DIR / "report_work"
OUT_PATH = OUT_DIR / "Actionizer智能任务管理应用设计报告.docx"
COVER_SCREENSHOT = Path(r"C:\Users\EIGHTA~1\AppData\Local\Temp\codex-clipboard-22c06b9e-0be3-4d63-89cd-424ac036a245.png")
LOGO_PATH = WORK_DIR / "cug_logo.png"

NAVY = "243B5A"
BLUE = "2E75B6"
LIGHT_BLUE = "EAF2F8"
LIGHT_GRAY = "F3F5F7"
MID_GRAY = "D9E1E8"
TEXT = RGBColor(0, 0, 0)


def set_east_asia_font(run, east_asia, ascii_font=None):
    run.font.name = ascii_font or east_asia
    rpr = run._element.get_or_add_rPr()
    rfonts = rpr.get_or_add_rFonts()
    rfonts.set(qn("w:eastAsia"), east_asia)
    rfonts.set(qn("w:ascii"), ascii_font or east_asia)
    rfonts.set(qn("w:hAnsi"), ascii_font or east_asia)


def set_style_font(style, east_asia, size, bold=False, ascii_font=None, color=TEXT):
    style.font.name = ascii_font or east_asia
    style.font.size = Pt(size)
    style.font.bold = bold
    style.font.color.rgb = color
    rpr = style.element.get_or_add_rPr()
    rfonts = rpr.get_or_add_rFonts()
    rfonts.set(qn("w:eastAsia"), east_asia)
    rfonts.set(qn("w:ascii"), ascii_font or east_asia)
    rfonts.set(qn("w:hAnsi"), ascii_font or east_asia)


def set_cell_shading(cell, fill):
    tc_pr = cell._tc.get_or_add_tcPr()
    shd = tc_pr.find(qn("w:shd"))
    if shd is None:
        shd = OxmlElement("w:shd")
        tc_pr.append(shd)
    shd.set(qn("w:fill"), fill)


def set_cell_margins(cell, top=90, start=100, bottom=90, end=100):
    tc = cell._tc
    tc_pr = tc.get_or_add_tcPr()
    tc_mar = tc_pr.first_child_found_in("w:tcMar")
    if tc_mar is None:
        tc_mar = OxmlElement("w:tcMar")
        tc_pr.append(tc_mar)
    for m, value in (("top", top), ("start", start), ("bottom", bottom), ("end", end)):
        node = tc_mar.find(qn(f"w:{m}"))
        if node is None:
            node = OxmlElement(f"w:{m}")
            tc_mar.append(node)
        node.set(qn("w:w"), str(value))
        node.set(qn("w:type"), "dxa")


def set_cell_border(cell, color="D6DCE4", size="4"):
    tc_pr = cell._tc.get_or_add_tcPr()
    borders = tc_pr.find(qn("w:tcBorders"))
    if borders is None:
        borders = OxmlElement("w:tcBorders")
        tc_pr.append(borders)
    for edge in ("top", "left", "bottom", "right", "insideH", "insideV"):
        tag = borders.find(qn(f"w:{edge}"))
        if tag is None:
            tag = OxmlElement(f"w:{edge}")
            borders.append(tag)
        tag.set(qn("w:val"), "single")
        tag.set(qn("w:sz"), size)
        tag.set(qn("w:color"), color)


def set_repeat_table_header(row):
    tr_pr = row._tr.get_or_add_trPr()
    tbl_header = OxmlElement("w:tblHeader")
    tbl_header.set(qn("w:val"), "true")
    tr_pr.append(tbl_header)


def set_repeat_no_split(row):
    tr_pr = row._tr.get_or_add_trPr()
    cant_split = OxmlElement("w:cantSplit")
    tr_pr.append(cant_split)


def set_run_text(run, size=10.5, bold=False, font="宋体", color=TEXT):
    set_east_asia_font(run, font, "Times New Roman" if font == "宋体" else font)
    run.font.size = Pt(size)
    run.font.bold = bold
    run.font.color.rgb = color


def add_page_number(paragraph):
    paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = paragraph.add_run()
    fld_begin = OxmlElement("w:fldChar")
    fld_begin.set(qn("w:fldCharType"), "begin")
    instr = OxmlElement("w:instrText")
    instr.set(qn("xml:space"), "preserve")
    instr.text = " PAGE "
    fld_sep = OxmlElement("w:fldChar")
    fld_sep.set(qn("w:fldCharType"), "separate")
    fld_end = OxmlElement("w:fldChar")
    fld_end.set(qn("w:fldCharType"), "end")
    run._r.extend([fld_begin, instr, fld_sep, fld_end])
    set_run_text(run, 9, font="微软雅黑", color=RGBColor(95, 105, 115))


def add_body(doc, text, bold_prefix=None, keep_with_next=False):
    p = doc.add_paragraph(style="正文")
    p.paragraph_format.keep_with_next = keep_with_next
    if bold_prefix and text.startswith(bold_prefix):
        r1 = p.add_run(bold_prefix)
        set_run_text(r1, 10.5, True, "宋体")
        r2 = p.add_run(text[len(bold_prefix):])
        set_run_text(r2)
    else:
        r = p.add_run(text)
        set_run_text(r)
    return p


def add_bullet(doc, text, level=0):
    p = doc.add_paragraph(style="列表正文")
    p.paragraph_format.left_indent = Cm(0.74 + level * 0.6)
    p.paragraph_format.first_line_indent = Cm(-0.42)
    r = p.add_run("•  " + text)
    set_run_text(r)
    return p


def add_caption(doc, text):
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(3)
    p.paragraph_format.space_after = Pt(8)
    r = p.add_run(text)
    set_run_text(r, 9, font="宋体", color=RGBColor(80, 85, 90))
    return p


def add_table(doc, headers, rows, widths=None, font_size=9.0):
    table = doc.add_table(rows=1, cols=len(headers))
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = False
    table.style = "Table Grid"
    hdr = table.rows[0]
    set_repeat_table_header(hdr)
    set_repeat_no_split(hdr)
    for i, text in enumerate(headers):
        cell = hdr.cells[i]
        cell.vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.CENTER
        set_cell_shading(cell, NAVY)
        set_cell_margins(cell)
        set_cell_border(cell, "FFFFFF", "3")
        if widths:
            cell.width = Cm(widths[i])
        p = cell.paragraphs[0]
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        p.paragraph_format.space_after = Pt(0)
        r = p.add_run(text)
        set_run_text(r, font_size, True, "微软雅黑", RGBColor(255, 255, 255))
    for ridx, row in enumerate(rows):
        cells = table.add_row().cells
        set_repeat_no_split(table.rows[-1])
        for i, text in enumerate(row):
            cell = cells[i]
            cell.vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.CENTER
            set_cell_margins(cell)
            set_cell_border(cell)
            if widths:
                cell.width = Cm(widths[i])
            if ridx % 2 == 1:
                set_cell_shading(cell, LIGHT_GRAY)
            p = cell.paragraphs[0]
            p.paragraph_format.space_after = Pt(0)
            p.paragraph_format.line_spacing = 1.15
            p.alignment = WD_ALIGN_PARAGRAPH.CENTER if i == 0 else WD_ALIGN_PARAGRAPH.LEFT
            r = p.add_run(str(text))
            set_run_text(r, font_size, False, "宋体")
    doc.add_paragraph().paragraph_format.space_after = Pt(0)
    return table


def add_heading(doc, text, level=1):
    p = doc.add_paragraph(style=f"Heading {level}")
    r = p.add_run(text)
    set_east_asia_font(r, "微软雅黑")
    return p


def crop_logo():
    WORK_DIR.mkdir(parents=True, exist_ok=True)
    if not COVER_SCREENSHOT.exists():
        return None
    with Image.open(COVER_SCREENSHOT) as image:
        # Crop only the university emblem from the reference cover.
        crop = image.crop((312, 112, 535, 342)).convert("RGB")
        crop.save(LOGO_PATH, quality=95)
    return LOGO_PATH


def build_document():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    logo = crop_logo()
    doc = Document()
    sec = doc.sections[0]
    sec.page_width = Cm(21.0)
    sec.page_height = Cm(29.7)
    sec.top_margin = Cm(2.4)
    sec.bottom_margin = Cm(2.2)
    sec.left_margin = Cm(2.6)
    sec.right_margin = Cm(2.4)
    sec.header_distance = Cm(1.0)
    sec.footer_distance = Cm(1.0)
    sec.different_first_page_header_footer = True

    styles = doc.styles
    normal = styles["Normal"]
    set_style_font(normal, "宋体", 10.5, ascii_font="Times New Roman")
    normal.paragraph_format.line_spacing = 1.5
    normal.paragraph_format.space_after = Pt(0)

    if "正文" not in styles:
        body_style = styles.add_style("正文", WD_STYLE_TYPE.PARAGRAPH)
    else:
        body_style = styles["正文"]
    set_style_font(body_style, "宋体", 10.5, ascii_font="Times New Roman")
    body_style.paragraph_format.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    body_style.paragraph_format.first_line_indent = Pt(21)
    body_style.paragraph_format.line_spacing_rule = WD_LINE_SPACING.ONE_POINT_FIVE
    body_style.paragraph_format.space_after = Pt(5)
    body_style.paragraph_format.widow_control = True

    if "列表正文" not in styles:
        list_style = styles.add_style("列表正文", WD_STYLE_TYPE.PARAGRAPH)
    else:
        list_style = styles["列表正文"]
    set_style_font(list_style, "宋体", 10.5, ascii_font="Times New Roman")
    list_style.paragraph_format.line_spacing = 1.35
    list_style.paragraph_format.space_after = Pt(3)

    heading_specs = {
        1: (16, 14, 8, True),
        2: (13, 10, 5, False),
        3: (11.5, 7, 3, False),
    }
    for level, (size, before, after, page_break) in heading_specs.items():
        style = styles[f"Heading {level}"]
        set_style_font(style, "微软雅黑", size, True)
        style.paragraph_format.space_before = Pt(before)
        style.paragraph_format.space_after = Pt(after)
        style.paragraph_format.keep_with_next = True
        style.paragraph_format.page_break_before = page_break
        style.paragraph_format.line_spacing = 1.15

    # Running header and page number, hidden on the cover through different-first-page.
    header_p = sec.header.paragraphs[0]
    header_p.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    rr = header_p.add_run("智能终端课程报告  |  Actionizer")
    set_run_text(rr, 8.5, font="微软雅黑", color=RGBColor(110, 118, 126))
    add_page_number(sec.footer.paragraphs[0])

    # Cover page modeled after the provided course-report cover.
    for _ in range(2):
        doc.add_paragraph()
    if logo:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        p.add_run().add_picture(str(logo), width=Inches(1.75))
    else:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        r = p.add_run("中国地质大学")
        set_run_text(r, 15, True, "微软雅黑", RGBColor(35, 120, 180))
    doc.add_paragraph()
    for text, size, gap in (
        ("智能终端", 22, 6),
        ("课程报告", 20, 20),
        ("Actionizer AI 智能任务管理应用设计", 19, 28),
    ):
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        p.paragraph_format.space_after = Pt(gap)
        r = p.add_run(text)
        set_run_text(r, size, True, "微软雅黑", RGBColor(36, 59, 90))

    info = doc.add_table(rows=4, cols=2)
    info.alignment = WD_TABLE_ALIGNMENT.CENTER
    info.autofit = False
    labels = ["学号", "班级序号", "姓名", "指导老师"]
    values = ["20241000547", "197241", "白佳琪", "郭明强"]
    for i in range(4):
        info.rows[i].height = Cm(0.8)
        info.rows[i].cells[0].width = Cm(3.1)
        info.rows[i].cells[1].width = Cm(5.8)
        for c in info.rows[i].cells:
            c.vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.CENTER
            tc_pr = c._tc.get_or_add_tcPr()
            borders = OxmlElement("w:tcBorders")
            for edge in ("top", "left", "right"):
                e = OxmlElement(f"w:{edge}")
                e.set(qn("w:val"), "nil")
                borders.append(e)
            bottom = OxmlElement("w:bottom")
            bottom.set(qn("w:val"), "single")
            bottom.set(qn("w:sz"), "5")
            bottom.set(qn("w:color"), "46566A")
            borders.append(bottom)
            tc_pr.append(borders)
        p0 = info.rows[i].cells[0].paragraphs[0]
        p0.alignment = WD_ALIGN_PARAGRAPH.RIGHT
        r0 = p0.add_run(labels[i] + "：")
        set_run_text(r0, 11, font="宋体", color=RGBColor(68, 78, 92))
        p1 = info.rows[i].cells[1].paragraphs[0]
        p1.alignment = WD_ALIGN_PARAGRAPH.CENTER
        r1 = p1.add_run(values[i])
        set_run_text(r1, 11, font="宋体", color=RGBColor(68, 78, 92))

    doc.add_paragraph().paragraph_format.space_after = Pt(15)
    for text, size, bold, gap in (
        ("中国地质大学（武汉）", 14, True, 8),
        ("计算机与智能学院", 11.5, False, 8),
        ("2026 年 11 月", 11.5, False, 0),
    ):
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        p.paragraph_format.space_after = Pt(gap)
        r = p.add_run(text)
        set_run_text(r, size, bold, "微软雅黑" if bold else "宋体", RGBColor(36, 59, 90))

    doc.add_page_break()

    # Abstract.
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_after = Pt(14)
    r = p.add_run("摘  要")
    set_run_text(r, 16, True, "微软雅黑")
    add_body(doc, "移动端待办工具解决了任务记录问题，却往往仍把“读通知、理解要求、提取时间、判断优先级、安排执行窗口”的认知劳动留给用户。大学生的课程群、年级群和学习平台通知，以及职场用户从聊天软件、邮件和会议中接收的安排，具有来源分散、表述不统一、时间信息隐含、任务相互冲突等特点。Actionizer 面向这种真实信息流，允许用户分享截图或复制通知文本，在设备本地完成 OCR，并在授权后使用大语言模型把自然语言转化为可执行任务。")
    add_body(doc, "本报告围绕产品动机、用户与场景、痛点与需求、AI 解决方案、竞品和竞争力展开。应用不仅提取事项、地点和时间，还区分固定时段与截止型任务，估算投入时长、难度和优先级，推荐执行窗口，并由本地排程器在新任务、延期或完成后自动重排；同时识别过期、无法按时完成和明确接收邮箱等风险信息。任务写入后，用户可选择删除源截图，减少相册冗余。完成任务则点亮动物星图，并在数量匹配时呈现具体星座形状，以持续反馈替代单一的勾选消失。")
    add_body(doc, "Actionizer 的核心价值不是“给传统待办增加一个 AI 按钮”，而是把任务从非结构化通知进入系统、被确认、被安排、被执行、被复盘和被激励的全过程连接起来，从信息提取进一步走向任务智能。")
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(8)
    r1 = p.add_run("关键词：")
    set_run_text(r1, 10.5, True, "宋体")
    r2 = p.add_run("移动待办；大语言模型；OCR；自动排程；任务风险；游戏化激励")
    set_run_text(r2)

    doc.add_page_break()
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_after = Pt(16)
    r = p.add_run("目  录")
    set_run_text(r, 16, True, "微软雅黑")
    toc_items = [
        ("第一章  背景与产品动机", "信息环境变化与设计目标"),
        ("第二章  用户定义与场景分析", "大学生、职场用户与典型使用链路"),
        ("第三章  痛点分析与需求转化", "从快速整理到任务协同"),
        ("第四章  解决方案与产品设计", "AI 任务智能、自动排程与星图激励"),
        ("第五章  竞品调研", "Todoist、Microsoft To Do、TickTick 与 Motion"),
        ("第六章  竞争力分析", "差异化价值、壁垒、风险与迭代策略"),
        ("第七章  总结与展望", "结论与后续方向"),
        ("参考文献", "官方产品资料与项目资料"),
    ]
    toc = doc.add_table(rows=0, cols=2)
    toc.alignment = WD_TABLE_ALIGNMENT.CENTER
    toc.autofit = False
    for idx, (title, desc) in enumerate(toc_items):
        cells = toc.add_row().cells
        cells[0].width = Cm(8.0)
        cells[1].width = Cm(7.5)
        for cell in cells:
            set_cell_margins(cell, 120, 100, 120, 100)
            tc_pr = cell._tc.get_or_add_tcPr()
            borders = OxmlElement("w:tcBorders")
            bottom = OxmlElement("w:bottom")
            bottom.set(qn("w:val"), "single")
            bottom.set(qn("w:sz"), "2")
            bottom.set(qn("w:color"), MID_GRAY)
            borders.append(bottom)
            tc_pr.append(borders)
        p0 = cells[0].paragraphs[0]
        r0 = p0.add_run(title)
        set_run_text(r0, 10.5, True, "微软雅黑", RGBColor(36, 59, 90))
        p1 = cells[1].paragraphs[0]
        r1 = p1.add_run(desc)
        set_run_text(r1, 9.5, font="宋体", color=RGBColor(80, 88, 96))

    # Chapter 1.
    add_heading(doc, "第一章 背景与产品动机", 1)
    add_heading(doc, "1.1 任务信息已迁移到碎片化沟通渠道", 2)
    add_body(doc, "今天的任务并不总是以“待办事项”的形式出现。学生可能在课程群中收到实验安排，在年级群中看到报名截止，在学习平台中得到作业要求；职场用户则从即时聊天、邮件、会议纪要或临时口头通知中接收工作。真正可执行的信息被包裹在背景说明、转发记录、附件要求和闲聊之中，同一条通知还可能同时包含时间、地点、提交方式、接收邮箱和多个子任务。")
    add_body(doc, "传统待办应用通常从一张空白输入框开始。用户必须先理解通知，再重新组织成标题、日期、提醒和优先级。这一过程看似简单，却发生频率高、切换成本大，并且特别容易在“稍后再录入”中遗漏。Actionizer 的第一层动机，是让任务管理从用户真实接收信息的入口开始：分享截图、导入图片或粘贴文字即可进入整理流程，不要求用户先成为自己的秘书。")

    add_heading(doc, "1.2 手工归纳与重复录入构成隐性负担", 2)
    add_body(doc, "手工录入的成本不只在打字。用户还要判断通知究竟要求“何时发生”还是“何时之前完成”，估算需要投入多长时间，决定是否应当立刻开始，并在多个任务之间重新排序。当任务增多时，记忆和规划会占据本应用于执行的注意力。尤其是只有截止日期的任务，如果仅记录截止点而没有推荐开始时间，用户很容易把“还没到期”误解为“还不用做”。")
    add_body(doc, "因此，产品目标不应止于把一句话复制到列表，而应把它转化为带有依据的任务对象：标题、时间类型、起止或截止时间、地点、预计耗时、难度、优先级、推荐执行窗口、可行性、风险原因、提交方式和明确接收邮箱。用户在写入前查看原文证据和置信度，保留最终决定权。")

    add_heading(doc, "1.3 三项核心产品动机", 2)
    add_table(doc,
              ["动机", "现实问题", "产品回应", "直接价值"],
              [
                  ["减少任务录入摩擦", "通知来自聊天、邮箱和学习平台，人工总结步骤多", "截图或文本经本地 OCR 与 LLM 转为结构化任务", "更快记录，降低遗漏"],
                  ["处理截图善后", "为记录事项保存大量临时截图，占据相册并造成查找负担", "任务确认保存后提供一键删除源截图，并再次确认", "用完即清理，保持相册整洁"],
                  ["建立持续激励", "普通待办完成后项目消失，成就感短暂", "完成任务点亮动物伙伴和星座形状，形成可回顾的成长图谱", "让完成行为可见、可积累"],
              ], [3.0, 4.4, 5.0, 3.3], 9.0)
    add_caption(doc, "表 1  Actionizer 的三项核心动机")

    add_heading(doc, "1.4 设计目标", 2)
    add_bullet(doc, "低摩擦：从系统分享面板、图片或文本直接进入任务确认页，尽量减少重复输入。")
    add_bullet(doc, "可信赖：展示证据、置信度和风险原因；AI 只给建议，写入前由用户确认。")
    add_bullet(doc, "可执行：从“记录什么时候到期”升级为“告诉用户何时做、是否来得及”。")
    add_bullet(doc, "可持续：用自动重排减少维护成本，用星图和动物成就提升长期使用意愿。")
    add_bullet(doc, "隐私优先：原图留在设备，本地 OCR 后仅在授权时上传识别文本，并支持撤回授权。")

    # Chapter 2.
    add_heading(doc, "第二章 用户定义与场景分析", 1)
    add_heading(doc, "2.1 核心用户", 2)
    add_table(doc,
              ["用户群", "任务来源", "典型特征", "主要诉求"],
              [
                  ["大学生", "课程群、年级群、学习平台、邮件、社团通知", "课程并行、截止密集、表达不统一，实验课还包含固定时段与地点", "快速提取作业与活动要求，避免漏交，并安排复习和完成时间"],
                  ["职场用户", "上司或同事聊天、工作邮件、会议纪要、项目群", "事项多、优先级变化快，常受会议和临时任务打断", "统一收集、按截止与重要性排序，评估工作量并动态重排"],
              ], [2.5, 4.6, 5.0, 4.0], 9.2)
    add_caption(doc, "表 2  核心用户画像")
    add_body(doc, "两类用户的共同点不是年龄或职业，而是任务被动到达、来源多且表达非结构化。产品因此以“需要助手记录并安排”的任务密集时刻为主要切入点，而不是替代所有笔记、项目管理或日历工具。")

    add_heading(doc, "2.2 典型场景", 2)
    add_heading(doc, "2.2.1 学生场景", 3)
    add_body(doc, "课程群发布“下周三实验课 14:00—16:00，地点未来城机房；报告于周五 22:00 前发到指定邮箱”。用户分享截图后，系统应拆分或关联固定时段与截止型任务，保留地点和接收邮箱，估算报告撰写时长，并在截止前安排工作窗口。若当前空闲时间不足，系统应明确标注风险，而不是仅设置一个周五提醒。")
    add_heading(doc, "2.2.2 职场场景", 3)
    add_body(doc, "项目群中临时增加汇报任务，原有任务已经占满当日。系统从通知中识别事项与截止时间，结合用户自定义优先级和预计耗时插入日程，自动后移低优先级工作；若延期或会议占用新增时间，则重新计算推荐执行窗口，并说明受影响的任务。")
    add_heading(doc, "2.2.3 批量整理场景", 3)
    add_body(doc, "用户连续收到多条课程、社团或项目通知，无法逐条梳理。此时 Actionizer 作为收件箱式入口先完成结构化，再通过待确认队列让用户批量校对。首页按照优先级、截止风险和推荐开始时间呈现，而不是按任务添加时间简单排列。")

    add_heading(doc, "2.3 用户旅程", 2)
    add_table(doc,
              ["阶段", "用户动作", "系统智能", "用户获得"],
              [
                  ["接收", "在聊天或邮箱看到通知", "等待系统分享或复制入口", "无需立刻手工总结"],
                  ["导入", "分享截图或粘贴文本", "本地 OCR、语义识别、证据定位", "形成可编辑草稿"],
                  ["确认", "核对字段并调整优先级", "解释时间类型、风险和建议", "保持控制权"],
                  ["安排", "保存任务", "自动排序、分配执行窗口、设置提醒", "知道先做什么和何时做"],
                  ["变化", "新增、延期、完成或删除任务", "本地快速重排并提示冲突", "计划持续可用"],
                  ["完成", "勾选任务", "点亮动物星图与星座", "获得可积累的成就反馈"],
              ], [2.1, 3.8, 5.2, 4.6], 9.0)
    add_caption(doc, "表 3  从通知到成就反馈的用户旅程")

    # Chapter 3.
    add_heading(doc, "第三章 痛点分析与需求转化", 1)
    add_heading(doc, "3.1 快速整理的痛点", 2)
    add_body(doc, "信息源之间缺乏统一格式，用户既要读懂自然语言，又要把它改写成待办字段。截图能保留上下文，但普通待办无法直接使用；复制文本虽然更轻量，却可能丢失布局和上下文。产品需要同时支持图片、文本和 Android 分享入口，并把识别结果放入可校对界面，而不是未经确认直接创建提醒。")

    add_heading(doc, "3.2 时间语义与工作量判断的痛点", 2)
    add_body(doc, "“周三 14:00 到 16:00 上实验课”表示固定时段；“周五 22:00 前提交”表示从当前时间到截止点之间可安排执行；“下周讨论”可能只有模糊时间。若三者都被当成单一日期，排程会失真。需求上必须明确 timeType：range、deadline、point 和 unknown，并把“截止跨度”与“实际投入时长”分开。")

    add_heading(doc, "3.3 多任务协调的痛点", 2)
    add_body(doc, "单个任务看起来都能完成，但它们竞争同一段空闲时间。新增任务、延期、完成或临时会议都会让旧计划失效。因此排序不能只看创建时间，也不能只看截止时间；需要综合用户优先级、截止紧迫度、预计耗时、固定日程和缓冲，并在状态变化后自动重排。首页应优先呈现真正需要先执行的任务。")

    add_heading(doc, "3.4 风险与核心信息遗漏的痛点", 2)
    add_body(doc, "传统提醒往往直到截止前才暴露问题。Actionizer 需要提前判断任务是否已过期、剩余可用时间是否小于预计投入时间、缓冲是否过少，并用“可行、存在风险、无法按时完成、已过期”给出清晰状态。若原文明确出现接收邮箱，应把邮箱作为核心字段突出显示，并保留包含邮箱的原文证据；系统不得推测不存在的邮箱。")

    add_heading(doc, "3.5 相册冗余与完成激励的痛点", 2)
    add_body(doc, "临时截图只是任务录入的中间材料，却会长期留在相册中。另一方面，普通待办的完成反馈通常只是划线或消失，不利于形成长期回顾。应用一端在任务安全写入后提供可撤销、二次确认的一键删除截图；另一端把完成记录转化为动物伙伴、猛兽成就和星座图形，使清理与积累同时发生。")

    doc.add_page_break()
    add_heading(doc, "3.6 痛点到功能需求的映射", 2)
    add_table(doc,
              ["痛点", "关键需求", "验收表现"],
              [
                  ["人工归纳慢", "截图、图片、文本与分享面板导入", "一次导入生成结构化草稿，允许快速纠错"],
                  ["时间含义混淆", "区分固定时段、截止、单点与未知时间", "截止任务从当前时间安排，不把跨度当作耗时"],
                  ["不知道先做什么", "优先级排序与推荐执行时间", "首页随优先级和风险排序，并展示安排原因"],
                  ["计划容易失效", "新增、延期、完成、删除后自动重排", "无需再次请求 AI 即可在本地快速更新"],
                  ["临近截止才发现来不及", "过期与可行性判断", "提前提示 expired、impossible 或 at risk"],
                  ["提交信息容易漏", "接收邮箱提取与证据", "仅在原文明确出现时高亮邮箱"],
                  ["截图堆积", "任务保存后可选删除源图", "删除前确认，失败时给出系统权限说明"],
                  ["完成感弱", "动物星图与真实星座形状", "不同类型和难度解锁不同动物，特定数量显示星座名称"],
              ], [3.4, 5.1, 6.1], 8.8)
    add_caption(doc, "表 4  痛点与产品需求映射")

    # Chapter 4.
    add_heading(doc, "第四章 解决方案与产品设计", 1)
    add_heading(doc, "4.1 总体解决路径", 2)
    add_body(doc, "AI 时代的解决方案不应把全部决策都交给模型。Actionizer 采用“设备本地 OCR + 云端 LLM 语义理解 + 本地确定性排程”的组合：OCR 负责把图像转成文字；LLM 负责理解非结构化表达、估算与解释；本地排程器负责稳定、快速、可重复地处理任务之间的约束。这样既利用模型的语言能力，又避免每次任务变化都产生网络请求、成本和不可预测等待。")
    add_table(doc,
              ["步骤", "输入", "处理", "输出与保障"],
              [
                  ["1 信息导入", "截图、相册图片、复制文本", "Android 分享入口接收内容", "保留来源，减少跳转"],
                  ["2 本地识别", "原始图片", "设备端 OCR", "原图不上传；得到识别文本"],
                  ["3 AI 理解", "经授权的识别文本", "提示词约束 JSON 字段、证据和置信度", "任务草稿、耗时、难度、风险、邮箱"],
                  ["4 人工确认", "模型建议与原文证据", "用户修改标题、时间和优先级", "确认后才写入任务库"],
                  ["5 本地排程", "任务库、固定时段、用户优先级", "确定性排序和时间槽分配", "推荐窗口、冲突与可行性提示"],
                  ["6 动态维护", "新增、延期、完成、删除", "局部或全量重排", "首页持续显示当前最重要任务"],
                  ["7 完成反馈", "已完成任务", "类型和难度分类、数量匹配星座", "动物伙伴、猛兽成就、星座名称"],
              ], [2.2, 3.5, 5.2, 4.6], 8.7)
    add_caption(doc, "表 5  Actionizer 端到端解决路径")

    add_heading(doc, "4.2 AI 从信息提取升级为任务智能", 2)
    add_body(doc, "提示词把模型角色定义为“任务智能规划器”，并要求忽略群聊寒暄和无关说明，保留提交方式与明确邮箱。输出使用固定 JSON 模式，限制时间类型、难度、优先级和可行性枚举，并要求证据片段与字段置信度。这种约束便于客户端校验，也降低自由文本难以解析的风险。")
    add_heading(doc, "4.2.1 判断任务持续时间", 3)
    add_body(doc, "对于实验课、会议等带明确开始和结束的事项，预计时长取固定区间；对于只有截止时间的作业、报告或报名任务，系统把当前时间视为可开始边界，但另行估算实际投入时长，不能把“现在到截止”的自然时间跨度误当成工作量。没有明确时间时给出近期建议，并标注低置信度以便用户确认。")
    add_heading(doc, "4.2.2 推荐执行时间与优先级", 3)
    add_body(doc, "模型根据任务语义给出难度、预计耗时和初始优先级；用户可覆盖优先级，覆盖结果拥有更高权重。推荐窗口应在截止前保留复核和提交缓冲，长任务可以拆分为多个连续或分散时间块。首页排序以用户优先级为首要信号，再结合截止风险、推荐开始时间和预计耗时，而不是按添加时间排序。")
    add_heading(doc, "4.2.3 自动排程与动态重排", 3)
    add_body(doc, "排程器先锁定固定时段，再在用户可用时间中分配截止型任务。高优先级、截止更近且风险更高的任务优先；同等级任务可使用最早截止时间与较短任务优先等规则稳定排序。新增任务、延期、完成、删除或用户修改耗时后，本地重新计算推荐窗口，因此即使网络不可用，计划仍能及时更新。")
    add_heading(doc, "4.2.4 过期与无法按时完成判断", 3)
    add_body(doc, "若截止早于当前时间，状态为已过期；若截止前可用时间小于剩余预计时长，状态为无法按时完成；若刚好能放入但缓冲很小，则标记存在风险。提示必须说明原因，例如“剩余 90 分钟，但预计需要 150 分钟”，并提供缩短范围、拆分任务、提高优先级或申请延期等操作建议。")
    add_heading(doc, "4.2.5 接收邮箱作为核心信息", 3)
    add_body(doc, "模型只有在原文明确给出接收或提交邮箱时才填充 submissionEmail，同时返回包含该邮箱的连续证据。任务确认页、详情页和截止提醒均以高显著性展示邮箱，支持复制，但不自动发送邮件，避免误投递和权限扩大。")

    add_heading(doc, "4.3 模型能力、超时与降级设计", 2)
    add_body(doc, "复杂通知需要较强的中文语义、时间推理和结构化输出能力，因此主模型应优先选择在指令遵循和 JSON 稳定性上表现更好的中大型模型；备用模型用于主模型超时、限流或服务异常。与此同时，客户端保留本地规则解析作为第三层保障。模型能力越强通常意味着响应更慢、成本更高，因此产品不能只通过“换更大模型”解决体验问题，而应把强模型、快速回退、严格超时和可编辑结果组合起来。")
    add_body(doc, "当前架构采用服务端主模型与备用模型分段超时，并在客户端总超时后回退到本地解析。用户看到的状态应区分“AI 分析成功”“AI 超时，已用本地规则整理”和“代理未配置”，避免无限等待。对于高频测试，还应记录端到端耗时、上游状态码、模型命中率和 JSON 校验失败率，利用真实用例决定主模型是否需要升级。")

    add_heading(doc, "4.4 截图删除与隐私设计", 2)
    add_body(doc, "一键删除截图应当是任务保存成功后的可选操作，而不是默认自动删除。系统先确认任务已持久化，再展示“删除源截图”按钮和二次确认；若 Android 存储权限或 URI 授权不允许直接删除，则转交系统确认界面。删除失败不能影响已经创建的任务，并应明确告诉用户原图仍在相册。")
    add_body(doc, "隐私方面，原图在设备本地完成 OCR，不直接发送给云端模型；只有用户明确同意后，识别文本才通过已登录账户和安全代理发送。用户可以撤回授权，之后继续使用本地规则。该设计把“方便”建立在可感知、可撤回和最小化上传的基础上。")

    add_heading(doc, "4.5 星图与动物成就设计", 2)
    add_body(doc, "星图不是装饰，而是完成历史的可视化档案。系统先根据项目、标签和关键词把任务分为学习、工作、运动、创作、社交和生活，再按难度映射为逐级增强的动物。例如学习任务可从知更鸟、雪鸮到金雕，工作任务可从河狸、灰狼到雄狮，运动任务可从野兔、骏马到猛虎。完成高难度任务时使用“征服猛兽”文案，强化挑战与成就之间的联系。")
    add_body(doc, "星点不固定围成圆环。当完成数量匹配特定主星数时，系统切换为可辨认的星座：3 个任务形成三角座，4 个任务形成南十字座，5 个任务形成仙后座，6 个任务形成天鹅座，7 个任务形成北斗七星，8 个任务形成天蝎座，9 个任务形成狮子座，10 个任务形成摩羯座，12 个任务形成双鱼座。界面同时显示星座名称和简短含义；其他数量则使用成长星河连接，继续引导用户解锁下一形状。")
    add_table(doc,
              ["任务类型", "低难度", "中等难度", "高难度"],
              [
                  ["学习", "知更鸟", "雪鸮", "金雕"],
                  ["工作", "河狸", "灰狼", "雄狮"],
                  ["运动", "野兔", "骏马", "猛虎"],
                  ["创作", "蜂鸟", "赤狐", "猎豹"],
                  ["社交", "海豚", "象群", "虎鲸"],
                  ["生活", "松鼠", "梅花鹿", "棕熊"],
              ], [3.0, 4.0, 4.0, 4.0], 9.2)
    add_caption(doc, "表 6  任务类型、难度与动物成就映射")

    doc.add_page_break()
    add_heading(doc, "4.6 关键界面与控件建议", 2)
    add_bullet(doc, "首页任务卡：优先级标识、截止倒计时、推荐执行窗口、预计耗时、风险状态和接收邮箱；默认按优先级与风险排序。")
    add_bullet(doc, "AI 结果确认页：原文证据高亮、字段置信度、时间类型说明、可编辑耗时与优先级，以及“为什么这样安排”的简短解释。")
    add_bullet(doc, "计划视图：按日展示固定事项与可移动任务块，允许用户锁定时间、拖动或暂停自动排程。")
    add_bullet(doc, "冲突提示卡：显示受影响任务、缺口时长和可执行的调整选项，而不是只显示红色警告。")
    add_bullet(doc, "保存后操作条：提供“删除源截图”和“保留原图”，默认保留并说明删除结果。")
    add_bullet(doc, "个人主页星图：支持拖动、缩放、点击动物查看对应任务，显示当前星座名称与下一解锁条件。")

    # Chapter 5.
    add_heading(doc, "第五章 竞品调研", 1)
    add_heading(doc, "5.1 调研范围与评价维度", 2)
    add_body(doc, "本报告选择 Todoist、Microsoft To Do、TickTick 和 Motion 作为代表。前两者覆盖主流个人待办与生态联动，TickTick 代表功能综合型效率工具，Motion 代表自动排程型产品。评价维度包括任务入口、自然语言与 AI 能力、时间与优先级、动态排程、风险提示、源截图处理和长期激励。资料来自各产品官方功能或帮助页面，访问日期为 2026 年 11 月 12 日。")

    add_heading(doc, "5.2 代表产品分析", 2)
    add_heading(doc, "5.2.1 Todoist", 3)
    add_body(doc, "Todoist 的 Quick Add 能在输入任务时解析日期、截止、标签、优先级和提醒，快速录入体验成熟[1]。其优势是跨平台、自然语言输入和稳定的任务组织；相较 Actionizer，主要差异在于 Actionizer 更强调从聊天通知截图或复制内容中自动理解完整上下文，并继续估算耗时、判断可行性和提取明确接收邮箱。")
    add_heading(doc, "5.2.2 Microsoft To Do", 3)
    add_body(doc, "Microsoft To Do 通过 My Day 提供建议，并能把 Outlook 中标记的邮件显示为任务，保留主题和预览，用户可进一步设置到期、提醒和重要性[2]。其优势是 Microsoft 生态连接和轻量使用；机会点在于跨聊天应用和学习平台的截图输入，以及对任务工作量和执行窗口的进一步分析。")
    add_heading(doc, "5.2.3 TickTick", 3)
    add_body(doc, "TickTick 集成日历、协作、统计、习惯、番茄钟、艾森豪威尔矩阵和倒计时等功能[3]，并允许为任务手动设置预计番茄数或时长[4]。其功能广度和个人效率体系突出；Actionizer 的差异不是与其比拼功能数量，而是把非结构化通知直接转为带风险与推荐时间的任务，并在任务保存后处理源截图。")
    add_heading(doc, "5.2.4 Motion", 3)
    add_body(doc, "Motion 会根据可用时间、任务时长、截止、优先级和日历事件自动安排任务，并在变化时重新调整；当任务无法放入截止前的时间槽时会给出警告[5]。它也支持 AI Chat、邮件和会议行动项等入口[6]。Motion 是最接近 Actionizer“任务智能”方向的竞品，其优势是成熟的日历排程；Actionizer 的机会在于更聚焦移动端通知截图、中文校园场景、本地 OCR、源截图善后与星图激励。")

    doc.add_page_break()
    add_heading(doc, "5.3 横向比较", 2)
    add_table(doc,
              ["产品", "任务入口与优势", "排程与智能", "相对机会"],
              [
                  ["Todoist", "Quick Add、自然语言日期与优先级、跨平台", "以录入和组织为强项，用户提供关键字段", "从整段通知和截图直接提炼任务、耗时、风险与邮箱"],
                  ["Microsoft To Do", "Outlook 标记邮件、My Day、生态联动", "基于到期和过期给出建议，设置轻量", "跨生态截图输入与更深入的工作量分析"],
                  ["TickTick", "日历、习惯、番茄钟、矩阵和统计完整", "支持时间管理，预计时长可由用户设置", "AI 自动估时、通知语义理解和源图清理"],
                  ["Motion", "任务、邮件、AI Chat、会议行动项与日历", "自动排程、动态重排、无法放入时警告", "移动截图入口、中文校园场景、隐私本地化与成就体验"],
                  ["Actionizer", "截图、图片、文本和分享面板；本地 OCR", "AI 估时与风险判断，本地自动排程和降级", "需继续验证识别准确率、排程质量、留存与商业模式"],
              ], [2.4, 4.7, 4.8, 4.6], 8.4)
    add_caption(doc, "表 7  竞品能力与 Actionizer 机会比较")
    add_body(doc, "调研表明，自动排程和多入口并非完全空白市场，因此竞争力不能建立在单一功能“首创”上。Actionizer 更合理的定位，是为收到大量中文通知的学生和职场个人提供移动端入口优势，并用一套轻量、透明的任务智能闭环降低从信息到行动的总成本。")

    # Chapter 6.
    add_heading(doc, "第六章 竞争力分析", 1)
    add_heading(doc, "6.1 差异化竞争力", 2)
    add_table(doc,
              ["竞争维度", "Actionizer 的设计", "形成的用户价值", "可复制难度"],
              [
                  ["输入入口", "面向聊天与通知截图、复制文本和系统分享", "任务从真实信息源直接进入，不必二次总结", "入口本身可复制，但场景数据和交互细节需要积累"],
                  ["任务智能", "时间类型、估时、难度、优先级、执行窗口、可行性和邮箱一体输出", "从“记下来”升级为“安排好并说明风险”", "依赖高质量提示词、验证规则与真实用例评测"],
                  ["离线排程", "模型负责语义，本地确定性引擎负责持续重排", "响应快、成本低、网络异常仍可用", "需要持续优化约束和可解释性"],
                  ["截图善后", "安全写入后可选一键删除源图", "减少相册垃圾，完成信息生命周期", "技术门槛一般，但易形成清晰产品记忆点"],
                  ["完成激励", "类型动物、难度进阶、数量匹配真实星座", "完成历史可见，提升成就感和回访动机", "视觉体系、内容和长期运营形成体验壁垒"],
                  ["隐私可信", "本地 OCR、文本授权上传、证据与置信度、可撤回", "降低用户对截图和敏感通知的顾虑", "需要端云一致的工程和合规投入"],
              ], [2.4, 5.0, 4.8, 4.3], 8.5)
    add_caption(doc, "表 8  Actionizer 竞争力构成")

    add_heading(doc, "6.2 核心优势", 2)
    add_heading(doc, "6.2.1 从入口到执行的闭环", 3)
    add_body(doc, "许多工具分别解决录入、日历或专注问题，Actionizer 的特色是把截图导入、语义提取、人工确认、自动排程、风险提示、截图清理和完成激励连接起来。用户不需要在多个应用间重复转写，产品价值也能在一次完整任务周期中被持续感知。")
    add_heading(doc, "6.2.2 面向中文校园与移动沟通场景", 3)
    add_body(doc, "课程群和年级群通知常包含“第几周”“课前”“周日晚”“发到某邮箱”等本土表达。围绕这些表达建立评测集、规则补偿和交互说明，可形成比通用国际工具更贴近目标用户的体验。职场场景则可共享同一套截图入口和任务智能能力，扩大产品边界。")
    add_heading(doc, "6.2.3 可解释且可退化", 3)
    add_body(doc, "证据片段、置信度、风险原因和排程依据让用户能够判断系统是否可靠。AI 超时或不可用时，本地规则与本地排程仍提供基础服务。相比所有步骤都依赖云端模型，这种架构在成本、响应和可用性上更适合移动端高频使用。")

    add_heading(doc, "6.3 竞争风险与应对", 2)
    add_table(doc,
              ["风险", "可能影响", "应对策略"],
              [
                  ["OCR 或模型误解", "错误时间和提醒造成信任下降", "保存前确认、证据高亮、低置信度警示、常见表达测试集"],
                  ["AI 响应超时", "用户等待后放弃导入", "主备模型分段超时、本地规则回退、缓存与可观测日志"],
                  ["自动排程不符合习惯", "用户频繁手动修改", "允许锁定、暂停、拖动和自定义优先级；学习偏好但保留解释"],
                  ["截图删除引发顾虑", "误删重要凭证", "默认保留、二次确认、只在任务写入成功后提供操作"],
                  ["竞品增加截图 AI", "入口差异缩小", "积累中文通知数据、排程质量、校园模板和星图内容体系"],
                  ["游戏化造成压力", "用户为图案而非真实目标完成任务", "强调个人成长，不设公开排名；允许关闭动效或隐藏难度称号"],
                  ["隐私与合规", "敏感通知外泄或用户不信任", "最小上传、明确授权、身份隔离、删除与撤回机制、安全代理"],
              ], [3.2, 5.0, 7.0], 8.8)
    add_caption(doc, "表 9  主要风险与缓解策略")

    add_heading(doc, "6.4 迭代与验证建议", 2)
    add_bullet(doc, "建立 100—300 条匿名化真实通知评测集，分别衡量标题、时间类型、时间、耗时、邮箱和风险状态的字段准确率。")
    add_bullet(doc, "把“从分享截图到确认保存”的完成率、平均耗时和修改字段数作为核心入口指标，而不只统计 AI 调用次数。")
    add_bullet(doc, "对自动排程记录用户接受、拖动、锁定和延期行为，评估推荐时间是否真正减少规划工作。")
    add_bullet(doc, "比较普通完成反馈与动物星图版本的次周留存、完成回顾次数和主动打开个人主页次数，验证激励价值。")
    add_bullet(doc, "优先完善稳定性和信任，再扩展团队协作、日历双向同步或邮件自动发送等高权限能力。")

    # Chapter 7.
    add_heading(doc, "第七章 总结与展望", 1)
    add_body(doc, "Actionizer 的出发点是一个常见却未被充分解决的问题：任务已经存在于聊天、邮件和学习平台中，用户却仍要手工把它们重新写成待办。产品利用本地 OCR 和大语言模型缩短信息到任务的距离，再用确定性排程把单个任务放进整体计划。它判断固定时段与截止型任务、估算投入、推荐执行时间、支持用户优先级、在变化后自动重排，并提前暴露过期和无法按时完成的风险。")
    add_body(doc, "与传统待办相比，本应用的特色还在于处理任务信息的完整生命周期：输入前减少转写，执行前提供计划，截止前提示风险，写入后可清理源截图，完成后将成果沉淀为动物星图和具体星座。竞品调研也表明，成熟工具在快速输入、生态集成、综合效率或自动排程方面各有优势，Actionizer 需要以移动通知场景、中文任务理解、隐私架构和激励体验形成组合差异，而不是依赖单一 AI 标签。")
    add_body(doc, "后续工作应围绕真实通知评测、排程可解释性、模型延迟与成本、Android 删除权限和长期激励效果持续验证。只有当用户在繁忙时刻能更快完成录入、在计划变化时少做维护、在截止前真正减少遗漏，并愿意回看自己的完成星图，Actionizer 才从“信息提取工具”成长为可信赖的任务智能助手。")

    # References.
    add_heading(doc, "参考文献", 1)
    references = [
        "[1] Todoist. Use Task Quick Add in Todoist. https://www.todoist.com/help/todoist/features/use-task-quick-add-in-todoist-va4Lhpzz，访问日期：2026-11-12。",
        "[2] Microsoft Support. Plan and connect with Microsoft To Do. https://support.microsoft.com/en-us/todo/plan-and-connect-with-microsoft-to-do，访问日期：2026-11-12。",
        "[3] TickTick. Features. https://ticktick.com/features，访问日期：2026-11-12。",
        "[4] TickTick Help. Focus on a Task. https://help.ticktick.com/articles/7055792921664028672，访问日期：2026-11-12。",
        "[5] Motion Help Center. Auto-scheduling. https://www.usemotion.com/help/time-management/auto-scheduling，访问日期：2026-11-12。",
        "[6] Motion Help Center. Task. https://www.usemotion.com/help/project-management/task，访问日期：2026-11-12。",
        "[7] Task Schedule Android 项目 README 与源代码说明，D:\\A-androidkaifa\\application，访问日期：2026-11-12。",
    ]
    for ref in references:
        p = doc.add_paragraph()
        p.paragraph_format.left_indent = Cm(0.8)
        p.paragraph_format.first_line_indent = Cm(-0.8)
        p.paragraph_format.line_spacing = 1.25
        p.paragraph_format.space_after = Pt(6)
        r = p.add_run(ref)
        set_run_text(r, 9.5, font="宋体")

    # Document metadata and update fields on open.
    doc.core_properties.title = "Actionizer AI 智能任务管理应用设计报告"
    doc.core_properties.subject = "智能终端课程报告"
    doc.core_properties.author = "白佳琪"
    doc.core_properties.keywords = "Actionizer, AI, OCR, 自动排程, 待办应用, 星图"
    settings = doc.settings._element
    update_fields = settings.find(qn("w:updateFields"))
    if update_fields is None:
        update_fields = OxmlElement("w:updateFields")
        settings.append(update_fields)
    update_fields.set(qn("w:val"), "true")

    doc.save(OUT_PATH)
    print(OUT_PATH)


if __name__ == "__main__":
    build_document()
