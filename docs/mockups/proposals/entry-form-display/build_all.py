#!/usr/bin/env python3
"""Approved entry form mockups in style A "light form" (9 screens, 360x780).

Reuses phone chrome / base icons from build.py and writes:
- docs/mockups/screens/entry-form/{05,06,07,09,15,20,22,23,24}-*.png
- docs/mockups/proposals/entry-form-display/src/<name>.html
"""
from __future__ import annotations

import subprocess
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from build import (  # noqa: E402
    BORDER,
    CHROME_PROFILE,
    H,
    ROOT,
    W,
    system_template,
    svg_icon as base_svg_icon,
)


def apply_system_360(img):
    """Same phone chrome as build.py, but copy the full status bar rows 0..29.

    This keeps the system status bar untouched when a scrim is drawn under it.
    """
    top_ext, bottom = system_template()
    out = img.copy()
    out[0:30] = top_ext[0:30]
    out[30:739, 0] = BORDER
    out[30:739, 359] = BORDER
    out[739:780] = bottom
    return out

OUT = HERE
SRC = OUT / "src"
SCREENS = ROOT / "docs/mockups/screens/entry-form"


def svg_icon(kind: str, size: int, color: str) -> str:
    if kind == "trash":
        body = (
            f'<g fill="none" stroke="{color}" stroke-width="1.9" '
            'stroke-linecap="round" stroke-linejoin="round">'
            '<path d="M4.5 7h15M9.2 7V4.6h5.6V7M6.7 7l.9 12a1.8 1.8 0 0 0 1.8 1.7h5.2'
            'a1.8 1.8 0 0 0 1.8-1.7l.9-12M10 11v5.8M14 11v5.8"/></g>'
        )
    elif kind == "plus":
        body = (
            f'<path fill="none" stroke="{color}" stroke-width="1.9" '
            'stroke-linecap="round" d="M12 5v14M5 12h14"/>'
        )
    elif kind == "chevron_right":
        body = (
            f'<path fill="none" stroke="{color}" stroke-width="1.9" '
            'stroke-linecap="round" stroke-linejoin="round" d="M9.5 6l6 6-6 6"/>'
        )
    elif kind == "error":
        body = (
            f'<g fill="none" stroke="{color}" stroke-width="1.7" stroke-linecap="round">'
            '<circle cx="12" cy="12" r="9"/>'
            f'<path d="M12 10.7v5.3"/><circle cx="12" cy="7.6" r="1" fill="{color}" stroke="none"/></g>'
        )
    else:
        return base_svg_icon(kind, size, color)
    return (
        f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" '
        f'xmlns="http://www.w3.org/2000/svg">{body}</svg>'
    )


BASE_CSS = """
* { box-sizing: border-box; }
html, body { margin: 0; padding: 0; width: 360px; height: 780px; overflow: hidden; }
body {
  background: #F7FAF9;
  color: #191C1C;
  font-family: "DejaVu Sans", Arial, sans-serif;
  -webkit-font-smoothing: antialiased;
}
.phone { position: relative; width: 360px; height: 780px; background: #F7FAF9; overflow: hidden; }
.header {
  position: absolute; left: 8px; right: 16px; top: 31px; height: 48px;
  display: flex; align-items: center;
}
.close { width: 48px; height: 48px; display: flex; align-items: center; justify-content: center; }
.title { margin-left: 4px; font-size: 22px; font-weight: 700; letter-spacing: 0.1px; white-space: nowrap; }
.header-actions { margin-left: auto; display: flex; align-items: center; }
.save-tile {
  width: 33px; height: 33px; border: 1.8px solid #00695C; border-radius: 9px;
  display: flex; align-items: center; justify-content: center;
  margin-right: 7.5px; flex: none;
}
.trash-tile {
  width: 33px; height: 33px; border: 1.8px solid #BA1A1A; border-radius: 9px;
  display: flex; align-items: center; justify-content: center;
  margin-right: 7.5px; flex: none;
}
.content { position: absolute; left: 24px; top: 106px; width: 312px; }
.caption {
  display: flex; align-items: center; gap: 6px; height: 16px;
  margin: 0 0 8px 2px;
  font-size: 13px; font-weight: 700; letter-spacing: 0.78px; color: #00695C;
  text-transform: uppercase; line-height: 16px;
}
.caption .cap-icon { display: inline-flex; width: 16px; height: 16px; align-items: center; justify-content: center; }
.value { font-size: 18px; font-weight: 700; line-height: 22px; color: #191C1C; }
.value.muted { color: #3F4948; }
.unit { font-size: 12px; font-weight: 700; line-height: 16px; color: #3F4948; white-space: nowrap; }
.block { margin-bottom: 14px; }
.block:last-child { margin-bottom: 0; }
.field {
  height: 48px; border-radius: 12px; background: #EDF1F0; border: 1px solid #DCE5E3;
  display: flex; align-items: center; justify-content: space-between;
  padding: 0 14px; min-width: 0;
}
.field.focus { background: #FFFFFF; border: 1.5px solid #00695C; padding: 0 13px; }
.field.error { background: #EDF1F0; border: 1.5px solid #BA1A1A; padding: 0 13px; }
.field.error .value, .field.error .unit { color: #BA1A1A; }
.field.ok { border: 1.5px solid #00695C; padding: 0 13px; }
.insulin-row { display: flex; gap: 12px; }
.insulin-row .field { flex: 1 1 0; padding: 0 11px; min-width: 0; }
.insulin-row .field .unit { font-size: 12px; letter-spacing: -0.1px; }
.insulin-col .field + .field { margin-top: 8px; }
.edit-row { display: flex; align-items: center; }
.edit-row .field { flex: 1 1 0; min-width: 0; }
.trash-btn {
  width: 48px; height: 48px; flex: none;
  display: flex; align-items: center; justify-content: center;
}
.comment-field { padding-right: 12px; }
.comment-text {
  font-size: 15px; line-height: 20px; color: #191C1C;
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis; min-width: 0;
}
.comment-chevron { display: flex; align-items: center; margin-left: 8px; flex: none; }
.edit-row .comment-field { padding-right: 10px; }
.edit-row .comment-chevron { margin-left: 6px; }
.comment-field.expanded {
  height: 86px; align-items: flex-start; justify-content: flex-start; padding: 13px 13px;
  background: #FFFFFF; border: 1.5px solid #00695C;
  font-size: 15px; line-height: 20px;
}
.comment-placeholder { color: #6F7978; white-space: nowrap; }
.cursor {
  display: inline-block; width: 1.5px; height: 18px; background: #00695C;
  vertical-align: -3px; margin-left: 1px;
}
.error-line {
  display: flex; align-items: center; gap: 5px; margin-top: 4px; height: 16px;
  font-size: 12px; font-weight: 400; line-height: 16px; color: #BA1A1A; white-space: nowrap;
}
.error-line .err-icon { display: inline-flex; width: 13px; height: 13px; align-items: center; justify-content: center; }
.actions {
  display: flex; align-items: center; height: 48px; margin-top: 12px;
}
.action-btn {
  flex: 1 1 0; height: 48px; display: flex; align-items: center; justify-content: center;
  color: #00695C; font-size: 14px; font-weight: 700; white-space: nowrap;
}
.action-btn .plus { display: inline-flex; margin-right: 6px; }
.removed-plate {
  height: 48px; border-radius: 12px; background: #EDF1F0;
  display: flex; align-items: center; justify-content: space-between;
  padding: 0 2px 0 16px;
}
.removed-text { font-size: 14px; font-weight: 500; color: #3F4948; }
.restore-btn {
  height: 48px; display: flex; align-items: center; padding: 0 14px;
  font-size: 14px; font-weight: 700; color: #00695C;
}
/* overlays */
.scrim { position: absolute; left: 0; right: 0; top: 0; bottom: 0; background: rgba(0, 0, 0, 0.42); z-index: 10; }
.sheet {
  position: absolute; left: 0; right: 0; top: 405px; bottom: 0;
  background: #E7ECEB; border-radius: 24px 24px 0 0; z-index: 20;
}
.sheet-handle {
  width: 36px; height: 4px; border-radius: 2px; background: #BFCBC9;
  margin: 8px auto 0;
}
.sheet-title {
  margin: 14px 20px 0; font-size: 16px; font-weight: 700; line-height: 20px; color: #191C1C;
}
.sheet-cards { margin: 11px 20px 0; }
.sheet-card {
  height: 58px; border-radius: 16px; background: #F7FAF9;
  border: 1px solid #BFCBC9; display: flex; align-items: center;
  padding: 0 12px; margin-bottom: 8px;
}
.sheet-card:last-child { margin-bottom: 0; }
.sheet-card.added { background: #EFF3F2; border-color: #D0D9D8; }
.sheet-card .tile {
  width: 40px; height: 40px; border-radius: 12px; flex: none;
  display: flex; align-items: center; justify-content: center; margin-right: 12px;
}
.sheet-card .labels { display: flex; flex-direction: column; min-width: 0; }
.sheet-card .card-title { font-size: 16px; font-weight: 700; line-height: 20px; color: #191C1C; }
.sheet-card.added .card-title { color: #6F7978; }
.sheet-card .card-sub { font-size: 13px; line-height: 17px; color: #6F7978; margin-top: 1px; }
.sheet-card .trail { margin-left: auto; display: flex; align-items: center; flex: none; }
.sugar-bg { background: #D9F2EE; }
.food-bg { background: #FBF0D9; }
.insulin-bg { background: #E3F0F8; }
.comment-bg { background: #CDEDE9; }
.dialog {
  position: absolute; left: 24px; right: 24px; top: 296px;
  background: #E7ECEB; border-radius: 16px; padding: 24px 24px 18px;
  z-index: 30;
}
.dialog-title { font-size: 16px; font-weight: 700; line-height: 22px; color: #191C1C; }
.dialog-msg { font-size: 13px; line-height: 18px; color: #3F4948; margin-top: 12px; }
.dialog-check {
  display: flex; align-items: center; gap: 12px; margin-top: 15px;
  font-size: 13px; line-height: 18px; color: #191C1C;
}
.checkbox {
  width: 18px; height: 18px; border: 1.6px solid #6F7978; border-radius: 3px;
  flex: none; background: transparent;
}
.dialog-actions {
  display: flex; justify-content: flex-end; align-items: center;
  gap: 6px; height: 48px; margin: 17px -12px 0 0;
}
.dialog-btn {
  height: 48px; padding: 0 12px; display: flex; align-items: center;
  font-size: 14px; font-weight: 700; white-space: nowrap;
}
.dialog-btn.cancel { color: #00695C; }
.dialog-btn.danger { color: #BA1A1A; }
"""


def header(edit: bool = False) -> str:
    close = svg_icon("close", 24, "#191C1C")
    check = svg_icon("check", 24, "#00695C")
    if edit:
        trash = svg_icon("trash", 24, "#BA1A1A")
        return (
            '<div class="header">'
            f'<div class="close">{close}</div>'
            '<div class="title">Редактировать</div>'
            '<div class="header-actions">'
            f'<div class="trash-tile">{trash}</div>'
            f'<div class="save-tile">{check}</div>'
            '</div></div>'
        )
    return (
        '<div class="header">'
        f'<div class="close">{close}</div>'
        '<div class="title">Новая</div>'
        '<div class="header-actions">'
        f'<div class="save-tile">{check}</div>'
        '</div></div>'
    )


def caption(label: str, icon: str | None = None) -> str:
    icon_html = f'<span class="cap-icon">{icon}</span>' if icon else ""
    return f'<div class="caption">{icon_html}{label}</div>'


def cap_icon(kind: str, size: int = 15, color: str | None = None) -> str:
    colors = {
        "drop": "#00695C",
        "apple": "#8A5A00",
        "insulin_short": "#245F85",
        "comment": "#00201D",
    }
    return svg_icon(kind, size, color or colors[kind])


def actions_html() -> str:
    plus = svg_icon("plus", 17, "#00695C")
    return (
        '<div class="actions">'
        f'<div class="action-btn"><span class="plus">{plus}</span>Добавить ещё</div>'
        '<div class="action-btn">Добавить всё</div>'
        '</div>'
    )


def sugar_block(value: str = "6,2", state: str = "") -> str:
    cls = "field"
    val_cls = "value"
    if state == "focus":
        cls += " focus"
    elif state == "error":
        cls += " error"
        val_cls += " error"
    return (
        '<div class="block">'
        + caption("Сахар", cap_icon("drop", 16))
        + f'<div class="{cls}"><span class="{val_cls}">{value}</span>'
        '<span class="unit">ммоль/л</span></div></div>'
    )


def food_block(value: str = "45", state: str = "", error: bool = False) -> str:
    cls = "field"
    if state == "error":
        cls += " error"
    html = (
        '<div class="block">'
        + caption("Еда", cap_icon("apple", 15))
        + f'<div class="{cls}"><span class="value">{value}</span>'
        '<span class="unit">углеводы, г</span></div>'
    )
    if error:
        html += error_line("Допустимо 1–999, целое число")
    return html + "</div>"


def insulin_row(short: str, long: str, error: bool = False) -> str:
    cls = "field error" if error else "field"
    html = (
        '<div class="block">'
        + caption("Инсулин", cap_icon("insulin_short", 15))
        + '<div class="insulin-row">'
        + f'<div class="{cls}"><span class="value">{short}</span><span class="unit">короткий, ед.</span></div>'
        + f'<div class="{cls}"><span class="value">{long}</span><span class="unit">длинный, ед.</span></div>'
        + '</div></div>'
    )
    return html


def error_line(text: str) -> str:
    icon = svg_icon("error", 13, "#BA1A1A")
    return f'<div class="error-line"><span class="err-icon">{icon}</span>{text}</div>'


def comment_collapsed(text: str = "Прошёл 15 тысяч шагов.", chevron: bool = True) -> str:
    chev = svg_icon("chevron_down", 18, "#6F7978") if chevron else ""
    chev_html = f'<span class="comment-chevron">{chev}</span>' if chevron else ""
    return (
        '<div class="block">'
        + caption("Комментарий", cap_icon("comment", 15))
        + '<div class="field comment-field">'
        + f'<span class="comment-text">{text}</span>'
        + chev_html
        + "</div></div>"
    )


def trash_btn() -> str:
    return f'<div class="trash-btn">{svg_icon("trash", 24, "#191C1C")}</div>'


def edit_row(field_html: str) -> str:
    return f'<div class="edit-row">{field_html}{trash_btn()}</div>'


def time_block() -> str:
    return (
        '<div class="block">'
        + caption("Время")
        + '<div class="field"><span class="value">28.12 · 14:32</span></div>'
        + "</div>"
    )


def sheet_html(added: set[str]) -> str:
    tiles = {
        "sugar": ("drop", 24, "sugar-bg", "#00695C"),
        "food": ("apple", 22, "food-bg", "#8A5A00"),
        "insulin": ("insulin_short", 22, "insulin-bg", "#245F85"),
        "comment": ("comment", 22, "comment-bg", "#00201D"),
    }
    rows = [
        ("sugar", "Сахар"),
        ("food", "Еда"),
        ("insulin", "Инсулин"),
        ("comment", "Комментарий"),
    ]
    cards = []
    for key, title in rows:
        kind, size, bg, fg = tiles[key]
        is_added = key in added
        cls = "sheet-card added" if is_added else "sheet-card"
        subtitle = '<span class="card-sub">Уже добавлено</span>' if is_added else ""
        if is_added:
            trail = svg_icon("check", 24, "#00695C")
        else:
            trail = svg_icon("chevron_right", 24, "#3F4948")
        cards.append(
            f'<div class="{cls}">'
            f'<span class="tile {bg}">{svg_icon(kind, size, fg)}</span>'
            f'<span class="labels"><span class="card-title">{title}</span>{subtitle}</span>'
            f'<span class="trail">{trail}</span>'
            "</div>"
        )
    return (
        '<div class="scrim"></div>'
        '<div class="sheet">'
        '<div class="sheet-handle"></div>'
        '<div class="sheet-title">Добавить в запись</div>'
        f'<div class="sheet-cards">{"".join(cards)}</div>'
        "</div>"
    )


def page(content: str, edit: bool = False, overlay: str = "") -> str:
    return f"""<!DOCTYPE html>
<html lang="ru"><head><meta charset="utf-8"><style>{BASE_CSS}
</style></head>
<body><div class="phone">{header(edit)}
{content}
{overlay}
</div></body></html>"""


# --- screen definitions ----------------------------------------------------
def screen_05() -> str:
    return page(
        '<div class="content">'
        + sugar_block("—", "focus").replace('class="value"', 'class="value muted"')
        + actions_html()
        + "</div>"
    )


def screen_06() -> str:
    return page(
        '<div class="content">'
        + sugar_block("6,2")
        + food_block("45")
        + insulin_row("4", "10")
        + comment_collapsed("Прошёл 15 тысяч шагов.")
        + "</div>"
    )


def screen_07() -> str:
    content = (
        '<div class="content">'
        + sugar_block("6,2", "focus")
        + actions_html()
        + "</div>"
    )
    return page(content, overlay=sheet_html({"sugar"}))


def screen_09() -> str:
    content = (
        '<div class="content">'
        + '<div class="block">'
        + caption("Комментарий", cap_icon("comment", 15))
        + '<div class="field comment-field expanded">'
        + '<span class="comment-placeholder">Добавьте комментарий…</span>'
        + '<span class="cursor"></span>'
        + "</div></div>"
        + actions_html()
        + "</div>"
    )
    return page(content)


def screen_15() -> str:
    content = (
        '<div class="content">'
        + '<div class="block">'
        + caption("Сахар", cap_icon("drop", 16))
        + '<div class="field error"><span class="value">40</span>'
        '<span class="unit">ммоль/л</span></div>'
        + error_line("Допустимо 0,5–35")
        + "</div>"
        + '<div class="block">'
        + caption("Еда", cap_icon("apple", 15))
        + '<div class="field error"><span class="value">0</span>'
        '<span class="unit">углеводы, г</span></div>'
        + error_line("Допустимо 1–999, целое число")
        + "</div>"
        + '<div class="block">'
        + caption("Инсулин", cap_icon("insulin_short", 15))
        + '<div class="field error"><span class="value">101</span>'
        '<span class="unit">короткий, ед.</span></div>'
        + error_line("Допустимо 1–100, целое число")
        + '<div class="field error" style="margin-top:8px"><span class="value">0</span>'
        '<span class="unit">длинный, ед.</span></div>'
        + error_line("Допустимо 1–100, целое число")
        + "</div>"
        + actions_html()
        + "</div>"
    )
    return page(content)


def edit_form_background(time: bool = True, sugar: str = "6,8", food: str = "45") -> str:
    parts = ['<div class="content">']
    if time:
        parts.append(time_block())
    sugar_field = (
        '<div class="field"><span class="value">' + sugar + '</span>'
        '<span class="unit">ммоль/л</span></div>'
    )
    parts.append(
        '<div class="block">'
        + caption("Сахар", cap_icon("drop", 16))
        + edit_row(sugar_field)
        + "</div>"
    )
    if food is not None:
        food_field = (
            '<div class="field"><span class="value">' + food + '</span>'
            '<span class="unit">углеводы, г</span></div>'
        )
        parts.append(
            '<div class="block">'
            + caption("Еда", cap_icon("apple", 15))
            + edit_row(food_field)
            + "</div>"
        )
    parts.append("</div>")
    return "".join(parts)


def screen_20() -> str:
    bg = edit_form_background(time=True, sugar="6,8", food="—")
    bg = bg.replace(
        '<div class="field"><span class="value">—</span><span class="unit">углеводы, г</span></div>',
        '<div class="field"><span class="value muted">—</span><span class="unit">углеводы, г</span></div>',
    )
    dialog = (
        '<div class="scrim"></div>'
        '<div class="dialog">'
        '<div class="dialog-title">Закрыть без сохранения?</div>'
        '<div class="dialog-msg">Изменения не будут сохранены.</div>'
        '<div class="dialog-check"><span class="checkbox"></span>Не спрашивать снова</div>'
        '<div class="dialog-actions">'
        '<div class="dialog-btn cancel">Отмена</div>'
        '<div class="dialog-btn danger">Не сохранять</div>'
        "</div></div>"
    )
    return page(bg, edit=True, overlay=dialog)


def screen_22() -> str:
    content = ['<div class="content">', time_block()]
    sugar_field = (
        '<div class="field"><span class="value">6,8</span>'
        '<span class="unit">ммоль/л</span></div>'
    )
    content.append(
        '<div class="block">'
        + caption("Сахар", cap_icon("drop", 16))
        + edit_row(sugar_field)
        + "</div>"
    )
    content.append(
        '<div class="block">'
        + caption("Еда", cap_icon("apple", 15))
        + '<div class="removed-plate"><span class="removed-text">Удалена</span>'
        '<span class="restore-btn">Вернуть</span></div>'
        + "</div>"
    )
    short_field = (
        '<div class="field"><span class="value">4</span>'
        '<span class="unit">короткий, ед.</span></div>'
    )
    long_field = (
        '<div class="field"><span class="value">12</span>'
        '<span class="unit">длинный, ед.</span></div>'
    )
    content.append(
        '<div class="block insulin-col">'
        + caption("Инсулин", cap_icon("insulin_short", 15))
        + edit_row(short_field)
        + '<div style="height:8px"></div>'
        + edit_row(long_field)
        + "</div>"
    )
    comment_field = (
        '<div class="field comment-field">'
        '<span class="comment-text">Перед обедом, всё хорошо</span>'
        f'<span class="comment-chevron">{svg_icon("chevron_down", 18, "#6F7978")}</span>'
        "</div>"
    )
    content.append(
        '<div class="block">'
        + caption("Комментарий", cap_icon("comment", 15))
        + edit_row(comment_field)
        + "</div>"
    )
    content.append("</div>")
    return page("".join(content), edit=True)


def screen_23() -> str:
    bg = edit_form_background(time=True, sugar="6,8", food="45")
    bg = bg.replace(
        "</div></div>", "</div></div>", 1
    )
    # actions after the last block, inside content
    bg = bg[: -len("</div>")] + actions_html() + "</div>"
    return page(bg, edit=True)


def screen_24() -> str:
    bg = edit_form_background(time=True, sugar="6,8", food="45")
    bg = bg[: -len("</div>")] + actions_html() + "</div>"
    return page(bg, edit=True, overlay=sheet_html({"sugar", "food"}))


SCREENS_MAP = {
    "05-entry-start": screen_05,
    "06-entry-all-four": screen_06,
    "07-entry-sheet": screen_07,
    "09-entry-from-comment": screen_09,
    "15-entry-errors": screen_15,
    "20-discard-confirm": screen_20,
    "22-remove-indicator": screen_22,
    "23-edit-add-field": screen_23,
    "24-edit-add-field-sheet": screen_24,
}


def render(name: str, html: str) -> None:
    SRC.mkdir(parents=True, exist_ok=True)
    html_path = SRC / f"{name}.html"
    html_path.write_text(html, encoding="utf-8")
    raw_png = OUT / f".{name}.raw.png"
    cmd = [
        "google-chrome",
        "--headless=new",
        "--disable-gpu",
        "--no-sandbox",
        "--hide-scrollbars",
        "--force-device-scale-factor=1",
        f"--user-data-dir={CHROME_PROFILE}",
        f"--window-size={W},{H}",
        f"--screenshot={raw_png}",
        html_path.as_uri(),
    ]
    subprocess.run(cmd, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    img = np.array(Image.open(raw_png).convert("RGB"))
    assert img.shape[:2] == (H, W), f"{name}: got {img.shape[:2]}"
    final = apply_system_360(img)
    SCREENS.mkdir(parents=True, exist_ok=True)
    out_path = SCREENS / f"{name}.png"
    Image.fromarray(final, "RGB").save(out_path, optimize=True)
    raw_png.unlink(missing_ok=True)
    print(f"OK {out_path.relative_to(ROOT)}")


if __name__ == "__main__":
    for name, fn in SCREENS_MAP.items():
        render(name, fn())
