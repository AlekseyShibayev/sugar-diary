#!/usr/bin/env python3
"""Approved entry form mockups in style A "light form" (9 screens, 360x780).

Renders all screens with the unified 360x780 phone chrome (template from
docs/mockups/screens/main/02-main-screen-v3.png) and writes:
- docs/mockups/screens/entry-form/{05,06,07,09,15,20,22,23,24}-*.png
- docs/mockups/proposals/entry-form-display/src/<name>.html
- docs/mockups/proposals/entry-form-display/a-light.png (copy of 06)
- docs/mockups/proposals/entry-form-display/edit-preview.png (20, 22, 23, 24)
"""
from __future__ import annotations

import shutil
import subprocess
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from build import (  # noqa: E402
    BG,
    BORDER,
    CHROME_PROFILE,
    H,
    ROOT,
    W,
    system_template,
    svg_icon as base_svg_icon,
)

OUT = HERE
SRC = OUT / "src"
SCREENS = ROOT / "docs/mockups/screens/entry-form"


def apply_system_360(img):
    """Overlay the unified phone chrome after all content, scrim and sheets.

    Status bar + divider (rows 0..26), rounded corners / side-frame pixels
    (rows 27..31), side borders (rows 32..738) and divider + nav bar
    (rows 739..779) are copied verbatim from the main-screen template, so
    scrim never darkens the system parts.
    """
    top, bottom = system_template()
    out = img.copy()
    out[0:27] = top[0:27]
    for y in range(27, 32):
        row = top[y]
        mask = ~np.all(row == BG, axis=-1)
        out[y, mask] = row[mask]
    out[32:739, 0] = BORDER
    out[32:739, 359] = BORDER
    out[739:780] = bottom
    return out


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
.header-actions { margin-left: auto; display: flex; align-items: center; flex: none; }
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
.unit { font-size: 12px; font-weight: 600; line-height: 16px; color: #3F4948; white-space: nowrap; }
.block { margin-bottom: 12px; }
.block:last-child { margin-bottom: 0; }
.field {
  height: 48px; border-radius: 12px; background: #EDF1F0; border: 1px solid #DCE5E3;
  display: flex; align-items: center; justify-content: space-between;
  padding: 0 14px; min-width: 0;
}
.field.focus { background: #FFFFFF; border: 1.5px solid #00695C; padding: 0 13px; }
.field.error { background: #EDF1F0; border: 1.5px solid #BA1A1A; padding: 0 13px; }
.field.error .value, .field.error .unit { color: #BA1A1A; }
.insulin-row { display: flex; gap: 12px; }
.insulin-row .field { flex: 1 1 0; padding: 0 11px; min-width: 0; }
.insulin-row .field .unit { font-size: 12px; letter-spacing: -0.1px; }
.insulin-col .field + .field { margin-top: 0; }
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
  color: #00695C; font-size: 14px; font-weight: 600; white-space: nowrap;
}
.action-btn .plus { display: inline-flex; margin-right: 6px; }
.removed-plate {
  height: 48px; border-radius: 12px; background: #EDF1F0;
  display: flex; align-items: center; justify-content: space-between;
  padding: 0 2px 0 16px;
}
.removed-text { font-size: 14px; font-weight: 500; color: #191C1C; }
.restore-btn {
  height: 48px; display: flex; align-items: center; padding: 0 14px;
  font-size: 14px; font-weight: 600; color: #00695C;
}
.comment-counter {
  width: 264px; margin-top: 4px; text-align: right;
  font-size: 12px; line-height: 16px; color: #3F4948;
}
/* overlays */
.scrim { position: absolute; left: 0; right: 0; top: 0; bottom: 0; background: rgba(16, 34, 31, 0.32); z-index: 10; }
.sheet {
  position: absolute; left: 0; right: 0; top: 419px; height: 320px;
  background: #E7ECEB; border-radius: 24px 24px 0 0; z-index: 20;
  padding: 8px 16px 16px; overflow: hidden;
}
.sheet-handle {
  width: 36px; height: 4px; border-radius: 2px; background: #BFCBC9;
  margin: 0 auto;
}
.sheet-title {
  margin: 12px 0 0; font-size: 16px; font-weight: 700; line-height: 20px; color: #191C1C;
}
.sheet-cards { margin-top: 12px; display: flex; flex-direction: column; gap: 8px; }
.sheet-card {
  height: 56px; width: 100%; border-radius: 16px; background: #F7FAF9;
  border: 1px solid #BFCBC9; display: flex; align-items: center;
  padding: 0 12px;
}
.sheet-card.added { background: #B2DFDB; border-color: #B2DFDB; }
.sheet-card .tile {
  width: 40px; height: 40px; border-radius: 12px; flex: none;
  display: flex; align-items: center; justify-content: center; margin-right: 12px;
}
.sheet-card .labels { display: flex; flex-direction: column; min-width: 0; }
.sheet-card .card-title { font-size: 16px; font-weight: 700; line-height: 20px; color: #191C1C; }
.sheet-card.added .card-title { color: #00332E; }
.sheet-card .card-sub { font-size: 13px; line-height: 17px; color: #3F4948; margin-top: 1px; }
.sheet-card.added .card-sub { color: #00332E; }
.sheet-card .trail { margin-left: auto; display: flex; align-items: center; flex: none; }
.sugar-bg { background: #D9F2EE; }
.food-bg { background: #FBF0D9; }
.insulin-bg { background: #E3F0F8; }
.comment-bg { background: #CDEDE9; }
.dialog {
  position: absolute; left: 24px; width: 312px; top: 291px;
  background: #E7ECEB; border-radius: 16px; padding: 24px;
  z-index: 30;
}
.dialog-title { font-size: 16px; font-weight: 700; line-height: 22px; color: #191C1C; }
.dialog-msg { font-size: 14px; line-height: 18px; color: #3F4948; margin-top: 6px; }
.dialog-check {
  display: flex; align-items: center; gap: 12px; margin-top: 12px;
  font-size: 14px; line-height: 20px; color: #191C1C;
}
.checkbox {
  width: 18px; height: 18px; border: 1.6px solid #6F7978; border-radius: 3px;
  flex: none; background: transparent;
}
.dialog-actions {
  display: flex; justify-content: flex-end; align-items: center;
  gap: 6px; height: 48px; margin: 10px -12px 0 0;
}
.dialog-btn {
  height: 48px; padding: 0 12px; border-radius: 12px; display: flex; align-items: center;
  font-size: 14px; font-weight: 600; white-space: nowrap;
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
    if value == "—":
        val_cls += " muted"
    return (
        '<div class="block">'
        + caption("Сахар", cap_icon("drop", 16))
        + f'<div class="{cls}"><span class="{val_cls}">{value}</span>'
        '<span class="unit">ммоль/л</span></div></div>'
    )


def food_block(value: str = "45", state: str = "", error: bool = False) -> str:
    cls = "field"
    val_cls = "value"
    if state == "error":
        cls += " error"
    if value == "—":
        val_cls += " muted"
    html = (
        '<div class="block">'
        + caption("Еда", cap_icon("apple", 15))
        + f'<div class="{cls}"><span class="{val_cls}">{value}</span>'
        '<span class="unit">углеводы, г</span></div>'
    )
    if error:
        html += error_line("Допустимо 1–999, целое число")
    return html + "</div>"


def insulin_row(short: str, long: str, error: bool = False) -> str:
    cls = "field error" if error else "field"
    return (
        '<div class="block">'
        + caption("Инсулин", cap_icon("insulin_short", 15))
        + '<div class="insulin-row">'
        + f'<div class="{cls}"><span class="value">{short}</span><span class="unit">короткий, ед.</span></div>'
        + f'<div class="{cls}"><span class="value">{long}</span><span class="unit">длинный, ед.</span></div>'
        + '</div></div>'
    )


def error_line(text: str) -> str:
    icon = svg_icon("error", 13, "#BA1A1A")
    return f'<div class="error-line"><span class="err-icon">{icon}</span>{text}</div>'


def comment_collapsed(text: str = "Прошёл 15 тысяч шагов.", chevron: bool = True) -> str:
    chev = svg_icon("chevron_down", 18, "#6F7978") if chevron else ""
    chev_html = f'<span class="comment-chevron">{chev}</span>' if chevron else ""
    return (
        '<div class="block">'
        + caption("Комментарий", cap_icon("comment", 16))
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
        "comment": ("comment", 24, "comment-bg", "#00201D"),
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
            trail = svg_icon("check", 24, "#00332E")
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
def sugar_edit_block(value: str = "6,8") -> str:
    field = (
        f'<div class="field"><span class="value">{value}</span>'
        '<span class="unit">ммоль/л</span></div>'
    )
    return (
        '<div class="block">'
        + caption("Сахар", cap_icon("drop", 16))
        + edit_row(field)
        + "</div>"
    )


def food_edit_block(value: str = "45") -> str:
    val_cls = "value muted" if value == "—" else "value"
    field = (
        f'<div class="field"><span class="{val_cls}">{value}</span>'
        '<span class="unit">углеводы, г</span></div>'
    )
    return (
        '<div class="block">'
        + caption("Еда", cap_icon("apple", 15))
        + edit_row(field)
        + "</div>"
    )


def edit_insulin_block() -> str:
    short_field = (
        '<div class="field"><span class="value">4</span>'
        '<span class="unit">короткий, ед.</span></div>'
    )
    long_field = (
        '<div class="field"><span class="value">12</span>'
        '<span class="unit">длинный, ед.</span></div>'
    )
    return (
        '<div class="block">'
        + caption("Инсулин", cap_icon("insulin_short", 15))
        + edit_row(short_field)
        + '<div style="height:8px"></div>'
        + edit_row(long_field)
        + "</div>"
    )


def comment_edit_block() -> str:
    chev = svg_icon("chevron_down", 18, "#6F7978")
    field = (
        '<div class="field comment-field">'
        '<span class="comment-text">Перед обедом, всё хорошо</span>'
        f'<span class="comment-chevron">{chev}</span>'
        "</div>"
    )
    return (
        '<div class="block">'
        + caption("Комментарий", cap_icon("comment", 16))
        + edit_row(field)
        + '<div class="comment-counter">24/500</div>'
        + "</div>"
    )


def screen_05() -> str:
    return page(
        '<div class="content">'
        + sugar_block("—", "focus")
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
        + caption("Комментарий", cap_icon("comment", 16))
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


def edit_form_background(sugar: str = "6,8", food: str = "45") -> str:
    parts = ['<div class="content">', time_block(), sugar_edit_block(sugar)]
    if food is not None:
        parts.append(food_edit_block(food))
    parts.append("</div>")
    return "".join(parts)


def screen_20() -> str:
    bg = edit_form_background(sugar="6,8", food="—")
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
    content = (
        '<div class="content">'
        + time_block()
        + sugar_edit_block("6,8")
        + '<div class="block">'
        + caption("Еда", cap_icon("apple", 15))
        + '<div class="removed-plate"><span class="removed-text">Удалена</span>'
        '<span class="restore-btn">Вернуть</span></div>'
        + "</div>"
        + edit_insulin_block()
        + comment_edit_block()
        + "</div>"
    )
    return page(content, edit=True)


def screen_23() -> str:
    bg = edit_form_background(sugar="6,8", food="45")
    bg = bg[: -len("</div>")] + actions_html() + "</div>"
    return page(bg, edit=True)


def screen_24() -> str:
    bg = edit_form_background(sugar="6,8", food="45")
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


def render(name: str, html: str) -> Path:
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
    return out_path


def build_preview() -> Path:
    """Compose 20, 22, 23, 24 side by side for quick review."""
    items = [
        ("20-discard-confirm", "20 · Закрытие без сохранения"),
        ("22-remove-indicator", "22 · Удалённый показатель"),
        ("23-edit-add-field", "23 · Добавить показатель"),
        ("24-edit-add-field-sheet", "24 · Шторка «Добавить в запись»"),
    ]
    margin, gap, card_w, pad = 40, 24, 384, 12
    card_h = 56 + pad + H + pad
    width = margin * 2 + card_w * len(items) + gap * (len(items) - 1)
    top_area = 100
    height = top_area + card_h + margin
    canvas = Image.new("RGB", (width, height), (238, 242, 241))
    draw = ImageDraw.Draw(canvas)
    font_path = Path("/usr/share/fonts/truetype/dejavu")
    f_title = ImageFont.truetype(str(font_path / "DejaVuSans-Bold.ttf"), 26)
    f_sub = ImageFont.truetype(str(font_path / "DejaVuSans.ttf"), 14)
    f_cap = ImageFont.truetype(str(font_path / "DejaVuSans-Bold.ttf"), 14)
    draw.text(
        (margin, 26),
        "Редактирование записи — стиль A «Лёгкая форма»",
        font=f_title,
        fill=(25, 28, 28),
    )
    draw.text(
        (margin, 64),
        "Макеты 20, 22, 23, 24 · 360×780 · единый системный шаблон и colorScrim",
        font=f_sub,
        fill=(63, 73, 72),
    )
    for idx, (name, caption_text) in enumerate(items):
        x = margin + idx * (card_w + gap)
        y = top_area
        draw.rounded_rectangle(
            (x, y, x + card_w, y + card_h),
            radius=20,
            fill=(255, 255, 255),
            outline=(220, 229, 227),
            width=1,
        )
        sx, sy = x + pad, y + pad
        draw.rounded_rectangle(
            (sx, sy, sx + W, sy + H),
            radius=28,
            fill=(235, 242, 240),
        )
        shot = Image.open(SCREENS / f"{name}.png").convert("RGB")
        canvas.paste(shot, (sx, sy))
        cap_y = sy + H + pad + 10
        draw.text(
            (x + card_w / 2, cap_y),
            caption_text,
            font=f_cap,
            fill=(25, 28, 28),
            anchor="ma",
        )
    out = OUT / "edit-preview.png"
    canvas.save(out, optimize=True)
    print(f"OK {out.relative_to(ROOT)}")
    return out


if __name__ == "__main__":
    for name, fn in SCREENS_MAP.items():
        render(name, fn())
    # Approved variant A reference = final 06 screen.
    shutil.copyfile(SCREENS / "06-entry-all-four.png", OUT / "a-light.png")
    shutil.copyfile(SRC / "06-entry-all-four.html", SRC / "a-light.html")
    print(f"OK {(OUT / 'a-light.png').relative_to(ROOT)}")
    build_preview()
