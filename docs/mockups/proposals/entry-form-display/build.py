#!/usr/bin/env python3
"""Proposal mockups: compact entry form display (3 variants).

Renders 360x780 screenshots and applies the unified phone chrome
(status bar / frame / system nav) from reference 01-first-launch.png.
"""
from __future__ import annotations

import subprocess
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[4]
OUT = Path(__file__).resolve().parent
SRC = OUT / "src"
REF = ROOT / "docs/mockups/screens/main/02-main-screen-v3.png"
CHROME_PROFILE = "/tmp/opencode/chrome-headless-entry-form"

W, H = 360, 780
BG = np.array([247, 250, 249], dtype=np.uint8)
BORDER = np.array([203, 216, 213], dtype=np.uint8)

# --- shared phone chrome (360x780 template from updated main mockup) -------
def system_template():
    """Return (top rows 0..31, bottom rows 739..779) of the 360x780 template."""
    ref = np.array(Image.open(REF).convert("RGB"))
    return ref[0:32].copy(), ref[739:780].copy()


def apply_system_360(img):
    top, bottom = system_template()
    out = img.copy()
    # Status bar + divider: never touched by content or scrim.
    out[0:27] = top[0:27]
    # Rounded top corners / side frame rows 27..31: only frame pixels.
    for y in range(27, 32):
        row = top[y]
        mask = ~np.all(row == BG, axis=-1)
        out[y, mask] = row[mask]
    # Side borders of the phone frame.
    out[32:739, 0] = BORDER
    out[32:739, 359] = BORDER
    # Divider + navigation bar (system, always on top).
    out[739:780] = bottom
    return out


# --- icons ----------------------------------------------------------------
def svg_icon(kind: str, size: int, color: str) -> str:
    if kind == "drop":
        body = (
            f'<path fill="{color}" d="M12,2.7C12,2.7 5,10.4 5,15a7,7 0,0 0,14 0'
            'c0,-4.6 -7,-12.3 -7,-12.3zM12,20a5,5 0,0 1,-5 -5c0,-0.7 0.2,-1.5 0.5,-2.3 '
            '0.7,1.5 2,2.3 3.4,2.3 0,1.4 1.1,2.5 2.5,2.5 0.3,0 0.6,-0.1 0.9,-0.2'
            'A5,5 0,0 1,12 20z"/>'
        )
    elif kind == "apple":
        body = (
            f'<g fill="none" stroke="{color}" stroke-width="2.7" '
            'stroke-linecap="round" stroke-linejoin="round">'
            '<path d="M12,20.94c1.5,0 2.75,1.06 4,1.06c3,0 6,-4.06 6,-9.44'
            'c0,-3.22 -2.35,-5.56 -5.5,-5.56c-1.5,0 -2.5,0.5 -4.5,0.5'
            's-3,-0.5 -4.5,-0.5C4.35,7 2,9.34 2,12.56c0,5.38 3,9.44 6,9.44'
            'c1.25,0 2.5,-1.06 4,-1.06z"/>'
            '<path d="M12,7.5c0,-2 1,-4 3,-4"/></g>'
        )
    elif kind == "insulin_short":
        body = (
            f'<g transform="rotate(-45 12 12)" fill="none" stroke="{color}" '
            'stroke-width="2.7" stroke-linecap="round" stroke-linejoin="round">'
            '<path d="M9.5,5h5v10h-5z"/>'
            '<path d="M12,2v3M12,15v7M10.5,19.5h3M9.5,8h2M13,11h2"/></g>'
        )
    elif kind == "insulin_long":
        body = (
            f'<g transform="translate(-3.5 -3.5)">'
            f'<g transform="translate(12 12) scale(0.58) translate(-12 -12)">'
            f'<g transform="rotate(-45 12 12)" fill="none" stroke="{color}" '
            'stroke-width="3.7" stroke-linecap="round" stroke-linejoin="round">'
            '<path d="M9.5,5h5v10h-5z"/>'
            '<path d="M12,2v3M12,15v7M10.5,19.5h3M9.5,8h2M13,11h2"/></g></g></g>'
            f'<g fill="none" stroke="{color}" stroke-linecap="round" stroke-linejoin="round">'
            '<path d="M17,13a4.2,4.2 0,1 0,0 8.4a4.2,4.2 0,1 0,0 -8.4" stroke-width="2.1"/>'
            '<path d="M17,15.2V17h1.6" stroke-width="1.9"/></g>'
        )
    elif kind == "comment":
        body = (
            f'<g fill="none" stroke="{color}" stroke-width="2" '
            'stroke-linecap="round" stroke-linejoin="round">'
            '<path d="M6.5 4.5H17.5A2 2 0 0 1 19.5 6.5V15A2 2 0 0 1 17.5 17H9'
            'L4.5 21V6.5A2 2 0 0 1 6.5 4.5Z"/>'
            '<path d="M7.5 9.3h9M7.5 12.6h5.5"/></g>'
        )
    elif kind == "close":
        body = (
            f'<path fill="{color}" d="M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 '
            '10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z"/>'
        )
    elif kind == "check":
        body = f'<path fill="{color}" d="M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z"/>'
    elif kind == "chevron_down":
        body = (
            f'<g fill="none" stroke="{color}" stroke-width="1.9" '
            'stroke-linecap="round" stroke-linejoin="round">'
            '<path d="M6 9.5l6 6 6-6"/></g>'
        )
    else:
        raise ValueError(kind)
    return (
        f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" '
        f'xmlns="http://www.w3.org/2000/svg">{body}</svg>'
    )


# --- shared layout --------------------------------------------------------
BASE_CSS = """
* { box-sizing: border-box; }
html, body { margin: 0; padding: 0; width: 360px; height: 780px; overflow: hidden; }
body {
  background: #F7FAF9;
  color: #191C1C;
  font-family: "DejaVu Sans", Arial, sans-serif;
  -webkit-font-smoothing: antialiased;
}
.phone { position: relative; width: 360px; height: 780px; background: #F7FAF9; }
.header {
  position: absolute; left: 8px; right: 16px; top: 31px; height: 48px;
  display: flex; align-items: center;
}
.close { width: 48px; height: 48px; display: flex; align-items: center; justify-content: center; }
.title { margin-left: 4px; font-size: 22px; font-weight: 700; letter-spacing: 0.1px; }
.header-actions { margin-left: auto; display: flex; align-items: center; }
.save-tile {
  width: 33px; height: 33px; border: 1.8px solid #00695C; border-radius: 9px;
  display: flex; align-items: center; justify-content: center;
  margin-right: 7.5px;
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
.unit { font-size: 12px; font-weight: 700; line-height: 16px; color: #3F4948; white-space: nowrap; }
.tile {
  border-radius: 12px; display: flex; align-items: center; justify-content: center; flex: none;
}
.sugar-bg { background: #D9F2EE; }
.sugar-fg { color: #00695C; }
.food-bg { background: #FBF0D9; }
.food-fg { color: #8A5A00; }
.insulin-bg { background: #E3F0F8; }
.insulin-fg { color: #245F85; }
.comment-bg { background: #CDEDE9; }
.comment-fg { color: #00201D; }
"""

HEADER = """
<div class="header">
  <div class="close">{close}</div>
  <div class="title">Новая</div>
  <div class="header-actions"><div class="save-tile">{check}</div></div>
</div>
"""


def page(css: str, content: str) -> str:
    header = HEADER.format(close=svg_icon("close", 24, "#191C1C"), check=svg_icon("check", 24, "#00695C"))
    return f"""<!DOCTYPE html>
<html lang="ru"><head><meta charset="utf-8"><style>{BASE_CSS}
{css}
</style></head>
<body><div class="phone">{header}
{content}
</div></body></html>"""


# --- Variant A: light form ------------------------------------------------
VARIANT_A_CSS = """
.block { margin-bottom: 12px; }
.block:last-child { margin-bottom: 0; }
.field {
  height: 48px; border-radius: 12px; background: #EDF1F0; border: 1px solid #DCE5E3;
  display: flex; align-items: center; justify-content: space-between;
  padding: 0 14px;
}
.field .value { font-size: 18px; }
.field.focus { background: #FFFFFF; border: 1.5px solid #00695C; padding: 0 13px; }
.insulin-row { display: flex; gap: 12px; }
.insulin-row .field { flex: 1 1 0; padding: 0 11px; min-width: 0; }
.insulin-row .field .unit { font-size: 12px; letter-spacing: -0.1px; }
.comment-field { padding-right: 12px; }
.comment-text { font-size: 15px; line-height: 20px; color: #191C1C; white-space: nowrap; overflow: hidden; }
.comment-chevron { display: flex; align-items: center; margin-left: 8px; flex: none; }
"""

VARIANT_A_CONTENT = """
<div class="content">
  <div class="block">
    <div class="caption"><span class="cap-icon">{drop}</span>Сахар</div>
    <div class="field"><span class="value">6,2</span><span class="unit">ммоль/л</span></div>
  </div>
  <div class="block">
    <div class="caption"><span class="cap-icon">{apple}</span>Еда</div>
    <div class="field"><span class="value">45</span><span class="unit">углеводы, г</span></div>
  </div>
  <div class="block">
    <div class="caption"><span class="cap-icon">{insulin}</span>Инсулин</div>
    <div class="insulin-row">
      <div class="field"><span class="value">4</span><span class="unit">короткий, ед.</span></div>
      <div class="field"><span class="value">10</span><span class="unit">длинный, ед.</span></div>
    </div>
  </div>
  <div class="block">
    <div class="caption"><span class="cap-icon">{comment}</span>Комментарий</div>
    <div class="field comment-field">
      <span class="comment-text">Прошёл 15 тысяч шагов.</span>
      <span class="comment-chevron">{chevron}</span>
    </div>
  </div>
</div>
""".format(
    drop=svg_icon("drop", 16, "#00695C"),
    apple=svg_icon("apple", 15, "#8A5A00"),
    insulin=svg_icon("insulin_short", 15, "#245F85"),
    comment=svg_icon("comment", 16, "#00201D"),
    chevron=svg_icon("chevron_down", 18, "#6F7978"),
)


# --- Variant B: grouped card rows ----------------------------------------
VARIANT_B_CSS = """
.card {
  border-radius: 16px; background: #E7ECEB; border: 1px solid #BFCBC9; overflow: hidden;
}
.row {
  display: flex; align-items: center; gap: 12px; padding: 0 14px; min-height: 64px;
}
.row + .row { border-top: 1px solid #DCE5E3; }
.row .tile { width: 36px; height: 36px; }
.row-label { font-size: 16px; font-weight: 700; }
.row-value { margin-left: auto; display: flex; align-items: baseline; gap: 6px; white-space: nowrap; }
.row-value .value { font-size: 18px; }
.insulin-row { min-height: 72px; padding-top: 11px; padding-bottom: 11px; }
.insulin-pairs {
  margin-left: auto; display: flex; flex-direction: column; gap: 5px; min-width: 146px;
}
.pair { display: flex; align-items: baseline; justify-content: space-between; gap: 10px; }
.pair .pair-label { font-size: 12px; font-weight: 700; color: #3F4948; white-space: nowrap; }
.pair .pair-value { font-size: 18px; font-weight: 700; line-height: 22px; white-space: nowrap; }
.pair .pair-value small { font-size: 12px; font-weight: 700; color: #3F4948; margin-left: 3px; }
.comment-row { align-items: center; min-height: 72px; }
.comment-col { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.comment-col .row-label { font-size: 16px; font-weight: 700; line-height: 20px; }
.comment-preview { font-size: 13px; line-height: 17px; color: #3F4948; white-space: nowrap; overflow: hidden; }
"""

VARIANT_B_CONTENT = """
<div class="content">
  <div class="card">
    <div class="row">
      <span class="tile sugar-bg sugar-fg">{drop}</span>
      <span class="row-label">Сахар</span>
      <span class="row-value"><span class="value">6,2</span><span class="unit">ммоль/л</span></span>
    </div>
    <div class="row">
      <span class="tile food-bg food-fg">{apple}</span>
      <span class="row-label">Еда</span>
      <span class="row-value"><span class="value">45</span><span class="unit">углеводы, г</span></span>
    </div>
    <div class="row insulin-row">
      <span class="tile insulin-bg insulin-fg">{insulin}</span>
      <span class="row-label">Инсулин</span>
      <div class="insulin-pairs">
        <div class="pair"><span class="pair-label">короткий, ед.</span><span class="pair-value">4</span></div>
        <div class="pair"><span class="pair-label">длинный, ед.</span><span class="pair-value">10</span></div>
      </div>
    </div>
    <div class="row comment-row">
      <span class="tile comment-bg comment-fg">{comment}</span>
      <div class="comment-col">
        <span class="row-label">Комментарий</span>
        <span class="comment-preview">Прошёл 15 тысяч шагов.</span>
      </div>
    </div>
  </div>
</div>
""".format(
    drop=svg_icon("drop", 22, "#00695C"),
    apple=svg_icon("apple", 21, "#8A5A00"),
    insulin=svg_icon("insulin_short", 21, "#245F85"),
    comment=svg_icon("comment", 21, "#00201D"),
)


# --- Variant C: dashboard tiles -------------------------------------------
VARIANT_C_CSS = """
.hero {
  height: 100px; border-radius: 16px; background: #E7ECEB; border: 1px solid #BFCBC9;
  display: flex; align-items: center; gap: 14px; padding: 0 16px; margin-bottom: 12px;
}
.hero .tile { width: 48px; height: 48px; }
.hero-col { display: flex; flex-direction: column; gap: 2px; }
.hero-cap { font-size: 12px; font-weight: 700; letter-spacing: 0.72px; color: #00695C; line-height: 16px; }
.hero-val { display: flex; align-items: baseline; gap: 8px; }
.hero-val .value { font-size: 30px; line-height: 36px; }
.grid { display: flex; gap: 12px; margin-bottom: 12px; }
.tile-card {
  flex: 1 1 0; min-width: 0; height: 112px; border-radius: 16px;
  background: #E7ECEB; border: 1px solid #BFCBC9; padding: 12px;
  display: flex; flex-direction: column;
}
.tile-head { display: flex; align-items: center; gap: 8px; }
.tile-head .tile { width: 32px; height: 32px; }
.tile-title { font-size: 14px; font-weight: 700; line-height: 18px; }
.food-val { margin-top: 8px; display: flex; align-items: baseline; gap: 5px; white-space: nowrap; }
.food-val .value { font-size: 23px; line-height: 28px; }
.food-val .unit { letter-spacing: -0.1px; }
.ins-rows { margin-top: 6px; display: flex; flex-direction: column; gap: 3px; }
.ins-row { display: flex; align-items: baseline; justify-content: space-between; gap: 4px; }
.ins-label { font-size: 12px; font-weight: 700; line-height: 15px; color: #3F4948; white-space: nowrap; }
.ins-val { display: flex; align-items: baseline; gap: 3px; white-space: nowrap; }
.ins-val .value { font-size: 18px; line-height: 20px; }
.comment-card {
  height: 62px; border-radius: 16px; background: #E7ECEB; border: 1px solid #BFCBC9;
  display: flex; align-items: center; gap: 12px; padding: 0 14px;
}
.comment-card .tile { width: 32px; height: 32px; }
.comment-col { display: flex; flex-direction: column; gap: 1px; min-width: 0; }
.comment-cap { font-size: 12px; font-weight: 700; letter-spacing: 0.6px; color: #00695C; line-height: 15px; }
.comment-preview { font-size: 14px; line-height: 19px; color: #191C1C; white-space: nowrap; overflow: hidden; }
"""

VARIANT_C_CONTENT = """
<div class="content">
  <div class="hero">
    <span class="tile sugar-bg sugar-fg">{drop}</span>
    <div class="hero-col">
      <span class="hero-cap">САХАР</span>
      <span class="hero-val"><span class="value">6,2</span><span class="unit">ммоль/л</span></span>
    </div>
  </div>
  <div class="grid">
    <div class="tile-card">
      <div class="tile-head">
        <span class="tile food-bg food-fg">{apple}</span>
        <span class="tile-title">Еда</span>
      </div>
      <div class="food-val"><span class="value">45</span><span class="unit">углеводы, г</span></div>
    </div>
    <div class="tile-card">
      <div class="tile-head">
        <span class="tile insulin-bg insulin-fg">{insulin}</span>
        <span class="tile-title">Инсулин</span>
      </div>
      <div class="ins-rows">
        <div class="ins-row">
          <span class="ins-label">короткий</span>
          <span class="ins-val"><span class="value">4</span><span class="unit">ед.</span></span>
        </div>
        <div class="ins-row">
          <span class="ins-label">длинный</span>
          <span class="ins-val"><span class="value">10</span><span class="unit">ед.</span></span>
        </div>
      </div>
    </div>
  </div>
  <div class="comment-card">
    <span class="tile comment-bg comment-fg">{comment}</span>
    <div class="comment-col">
      <span class="comment-cap">КОММЕНТАРИЙ</span>
      <span class="comment-preview">Прошёл 15 тысяч шагов.</span>
    </div>
  </div>
</div>
""".format(
    drop=svg_icon("drop", 27, "#00695C"),
    apple=svg_icon("apple", 19, "#8A5A00"),
    insulin=svg_icon("insulin_short", 19, "#245F85"),
    comment=svg_icon("comment", 19, "#00201D"),
)


VARIANTS = {
    "a-light": (VARIANT_A_CSS, VARIANT_A_CONTENT),
    "b-card": (VARIANT_B_CSS, VARIANT_B_CONTENT),
    "c-tiles": (VARIANT_C_CSS, VARIANT_C_CONTENT),
}


def render(name: str, css: str, content: str) -> None:
    SRC.mkdir(parents=True, exist_ok=True)
    html_path = SRC / f"{name}.html"
    html_path.write_text(page(css, content), encoding="utf-8")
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
    out_path = OUT / f"{name}.png"
    Image.fromarray(final, "RGB").save(out_path, optimize=True)
    raw_png.unlink(missing_ok=True)
    print(f"OK {out_path.relative_to(ROOT)}")


if __name__ == "__main__":
    for name, (css, content) in VARIANTS.items():
        render(name, css, content)
