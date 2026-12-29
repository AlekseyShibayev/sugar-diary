#!/usr/bin/env python3
"""Собирает docs/mockups/gallery.html из docs/mockups/registry.md.

Реестр — единственный источник списка и статусов макетов.
Запуск из корня репозитория:
    python3 docs/mockups/build_gallery.py
"""

from __future__ import annotations

import html
import re
import sys
from dataclasses import dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parent
REGISTRY = ROOT / "registry.md"
OUTPUT = ROOT / "gallery.html"

IMAGE_EXTENSIONS = {".png", ".jpg", ".jpeg", ".webp", ".gif", ".svg"}
LINK_RE = re.compile(r"\[([^\]]+)\]\(([^)]+)\)")
CODE_RE = re.compile(r"`([^`]+)`")


@dataclass
class Mockup:
    label: str
    target: str
    description: str
    approved: bool
    section: str


@dataclass
class Section:
    title: str
    mockups: list[Mockup]


def parse_registry(text: str) -> list[Section]:
    sections: list[Section] = []
    current: Section | None = None

    for raw_line in text.splitlines():
        line = raw_line.strip()
        if line.startswith("## "):
            current = Section(title=line[3:].strip(), mockups=[])
            sections.append(current)
            continue
        if current is None or not line.startswith("|"):
            continue

        cells = [cell.strip() for cell in line.strip("|").split("|")]
        if len(cells) < 3 or cells[0] == "Макет" or set(cells[0]) <= {"-", ":"}:
            continue

        match = LINK_RE.search(cells[0])
        if not match:
            raise ValueError(f"Не найдена ссылка в строке реестра: {raw_line}")
        label, target = match.group(1).strip(), match.group(2).strip()
        description = cells[1]
        approved = cells[2].strip().lower() in {"да", "yes", "true"}
        current.mockups.append(
            Mockup(
                label=label,
                target=target,
                description=description,
                approved=approved,
                section=current.title,
            )
        )

    return [section for section in sections if section.mockups]


def validate_targets(sections: list[Section]) -> list[str]:
    missing: list[str] = []
    for section in sections:
        for mockup in section.mockups:
            path_part = mockup.target.split("#", 1)[0].split("?", 1)[0]
            if not path_part or re.match(r"^[a-z]+://", path_part, re.I):
                continue
            if not (ROOT / path_part).exists():
                missing.append(f"{section.title}: {mockup.target}")
    return missing


def inline_markdown(text: str) -> str:
    escaped = html.escape(text, quote=True)
    return CODE_RE.sub(r"<code>\1</code>", escaped)


def is_image(target: str) -> bool:
    path_part = target.split("#", 1)[0].split("?", 1)[0]
    return Path(path_part).suffix.lower() in IMAGE_EXTENSIONS


def render_card(mockup: Mockup, index: int) -> str:
    status_text = "Согласовано" if mockup.approved else "На согласовании"
    status_class = "approved" if mockup.approved else "pending"
    search_text = " ".join(
        [mockup.label, mockup.description, mockup.section, status_text]
    ).lower()
    description = inline_markdown(mockup.description)
    target = html.escape(mockup.target, quote=True)
    label = html.escape(mockup.label, quote=True)

    if is_image(mockup.target):
        image_path = html.escape(mockup.target.split("#", 1)[0], quote=True)
        desc_text = html.escape(mockup.description, quote=True)
        preview = f"""
        <button class="preview" type="button" data-preview="{index}"
          data-src="{image_path}" data-title="{desc_text}">
          <img src="{image_path}" alt="{desc_text}" loading="lazy">
        </button>""".strip()
        footer_link = (
            f'<a class="open-link" href="{target}" target="_blank" '
            f'rel="noopener">Открыть файл</a>'
        )
    else:
        preview = f"""
        <a class="doc-preview" href="{target}" target="_blank" rel="noopener">
          <span class="doc-icon" aria-hidden="true">HTML</span>
          <span class="doc-name">{label}</span>
        </a>""".strip()
        footer_link = (
            f'<a class="open-link" href="{target}" target="_blank" '
            f'rel="noopener">Открыть страницу</a>'
        )

    return f"""
      <article class="card" data-status="{'yes' if mockup.approved else 'no'}"
        data-search="{html.escape(search_text, quote=True)}">
        {preview}
        <div class="card-body">
          <span class="status {status_class}">{status_text}</span>
          <p class="desc">{description}</p>
          <div class="card-foot">
            <code class="file">{label}</code>
            {footer_link}
          </div>
        </div>
      </article>"""


def render_html(sections: list[Section]) -> str:
    total = sum(len(section.mockups) for section in sections)
    approved = sum(
        1 for section in sections for mockup in section.mockups if mockup.approved
    )
    pending = total - approved

    nav_links = "\n".join(
        f'<a href="#section-{i}">{html.escape(section.title)}</a>'
        for i, section in enumerate(sections, 1)
    )
    blocks: list[str] = []
    card_index = 0
    for i, section in enumerate(sections, 1):
        cards = []
        for mockup in section.mockups:
            card_index += 1
            cards.append(render_card(mockup, card_index))
        approved_in_section = sum(1 for m in section.mockups if m.approved)
        blocks.append(
            f"""
    <section class="section" id="section-{i}">
      <div class="section-head">
        <h2>{html.escape(section.title)}</h2>
        <span class="section-count">{len(section.mockups)} макет(ов) · согласовано {approved_in_section}</span>
      </div>
      <div class="grid">{''.join(cards)}
      </div>
    </section>"""
        )

    return f"""<!DOCTYPE html>
<html lang="ru">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Sugar Diary — галерея макетов</title>
<style>
  :root {{
    --bg: #edf4f2;
    --text: #16211f;
    --muted: #4b5d5a;
    --line: #d3e0dd;
    --card: #ffffff;
    --soft: #f7faf9;
    --teal: #00695c;
    --teal-strong: #005248;
    --pending: #8a6a1f;
    --pending-bg: #fbf0d9;
    --done-bg: #cdeae5;
  }}
  * {{ box-sizing: border-box; }}
  html {{ scroll-behavior: smooth; }}
  body {{
    margin: 0;
    background: var(--bg);
    color: var(--text);
    font-family: -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
    -webkit-font-smoothing: antialiased;
    line-height: 1.45;
  }}
  .topbar {{
    position: sticky; top: 0; z-index: 30;
    background: rgba(237, 244, 242, .94);
    backdrop-filter: blur(10px);
    border-bottom: 1px solid var(--line);
    padding: 12px 32px;
  }}
  .topbar-row {{ display: flex; align-items: center; gap: 12px 18px; flex-wrap: wrap; max-width: 1440px; margin: 0 auto; }}
  .topbar h1 {{ font-size: 17px; margin: 0; }}
  .hint {{ font-size: 12px; color: var(--muted); }}
  .controls {{ display: flex; align-items: center; gap: 8px; flex-wrap: wrap; margin-left: auto; }}
  .search {{
    width: 240px; max-width: 60vw; padding: 8px 11px;
    border: 1px solid var(--line); border-radius: 9px;
    background: #fff; color: var(--text); font: inherit; font-size: 13px;
  }}
  .search:focus {{ outline: 2px solid rgba(0, 105, 92, .35); outline-offset: 1px; border-color: var(--teal); }}
  .filter {{
    border: 1px solid var(--line); background: #fff; color: var(--muted);
    padding: 7px 11px; border-radius: 9px; font: inherit; font-size: 12px; font-weight: 700; cursor: pointer;
  }}
  .filter:hover {{ border-color: var(--teal); color: var(--text); }}
  .filter[aria-pressed="true"] {{ background: var(--teal); border-color: var(--teal); color: #fff; }}
  .filter .n {{ opacity: .75; font-weight: 600; }}
  .section-nav {{
    max-width: 1440px; margin: 0 auto; padding: 8px 32px 10px;
    display: flex; gap: 6px; flex-wrap: wrap;
    border-top: 1px solid rgba(211, 224, 221, .7);
    margin-top: 10px;
  }}
  .section-nav a {{
    color: var(--muted); text-decoration: none; font-size: 12px; font-weight: 700;
    padding: 5px 9px; border-radius: 8px; border: 1px solid transparent;
  }}
  .section-nav a:hover {{ border-color: var(--line); background: #fff; color: var(--text); }}
  main {{ max-width: 1440px; margin: 0 auto; padding: 22px 32px 64px; }}
  .intro {{ font-size: 13px; color: var(--muted); margin: 0 0 22px; }}
  .intro b {{ color: var(--text); }}
  .section {{ margin-bottom: 48px; scroll-margin-top: 130px; }}
  .section.hidden {{ display: none; }}
  .section-head {{ display: flex; align-items: baseline; gap: 12px; flex-wrap: wrap; margin-bottom: 12px; }}
  .section-head h2 {{ font-size: 20px; margin: 0; letter-spacing: -.1px; }}
  .section-count {{ font-size: 12px; color: var(--muted); }}
  .grid {{
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
    gap: 16px;
  }}
  .card {{
    background: var(--card); border: 1px solid var(--line); border-radius: 16px;
    overflow: hidden; display: flex; flex-direction: column;
    box-shadow: 0 6px 18px rgba(17, 43, 40, .04);
  }}
  .card.hidden {{ display: none; }}
  .preview {{
    display: flex; align-items: center; justify-content: center;
    width: 100%; height: 416px; padding: 12px;
    background: var(--soft); border: 0; border-bottom: 1px solid var(--line);
    cursor: zoom-in;
  }}
  .preview img {{ max-width: 100%; max-height: 100%; display: block; border-radius: 14px; }}
  .doc-preview {{
    display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 10px;
    width: 100%; height: 416px; padding: 20px;
    background: var(--soft); border-bottom: 1px solid var(--line);
    color: var(--text); text-decoration: none;
  }}
  .doc-preview:hover .doc-icon {{ background: var(--teal-strong); }}
  .doc-icon {{
    display: inline-flex; align-items: center; justify-content: center;
    width: 74px; height: 74px; border-radius: 18px;
    background: var(--teal); color: #fff; font-size: 13px; font-weight: 800; letter-spacing: .5px;
  }}
  .doc-name {{ font-size: 12px; color: var(--muted); text-align: center; word-break: break-word; }}
  .card-body {{ padding: 12px 14px 14px; display: flex; flex-direction: column; gap: 8px; flex: 1; }}
  .status {{
    align-self: flex-start; font-size: 11px; font-weight: 800;
    padding: 3px 8px; border-radius: 999px;
  }}
  .status.approved {{ background: var(--done-bg); color: var(--teal); }}
  .status.pending {{ background: var(--pending-bg); color: var(--pending); }}
  .desc {{ margin: 0; font-size: 13px; color: var(--text); flex: 1; }}
  .desc code {{ font-size: 11px; color: var(--teal); }}
  .card-foot {{ display: flex; align-items: center; justify-content: space-between; gap: 8px; flex-wrap: wrap; }}
  .file {{ font-size: 11px; color: var(--muted); overflow-wrap: anywhere; }}
  .open-link {{ font-size: 12px; font-weight: 700; color: var(--teal); text-decoration: none; }}
  .open-link:hover {{ text-decoration: underline; }}
  .empty {{ display: none; text-align: center; color: var(--muted); font-size: 14px; padding: 48px 0; }}
  .empty.visible {{ display: block; }}
  .lightbox {{
    position: fixed; inset: 0; z-index: 100; display: none;
    align-items: center; justify-content: center; padding: 24px;
    background: rgba(14, 20, 24, .78);
  }}
  .lightbox.open {{ display: flex; }}
  .lightbox-inner {{ display: flex; flex-direction: column; gap: 12px; max-width: 94vw; max-height: 94vh; }}
  .lightbox img {{
    max-width: 94vw; max-height: calc(94vh - 64px); object-fit: contain;
    background: var(--soft); border-radius: 16px; box-shadow: 0 18px 50px rgba(0, 0, 0, .35);
  }}
  .lightbox-bar {{ display: flex; align-items: center; justify-content: space-between; gap: 14px; color: #fff; font-size: 13px; }}
  .lightbox-actions {{ display: flex; gap: 8px; flex: none; }}
  .lightbox a, .lightbox button {{
    font: inherit; font-size: 12px; font-weight: 700; cursor: pointer;
    padding: 7px 11px; border-radius: 9px; border: 1px solid rgba(255, 255, 255, .35);
    background: rgba(255, 255, 255, .12); color: #fff; text-decoration: none;
  }}
  .lightbox a:hover, .lightbox button:hover {{ background: rgba(255, 255, 255, .24); }}
  @media (max-width: 640px) {{
    .topbar {{ padding: 10px 16px; }}
    .section-nav {{ padding: 8px 16px 10px; }}
    main {{ padding: 18px 16px 48px; }}
    .preview, .doc-preview {{ height: 338px; }}
    .controls {{ margin-left: 0; }}
  }}
</style>
</head>
<body>
<header class="topbar">
  <div class="topbar-row">
    <h1>Sugar Diary — галерея макетов</h1>
    <span class="hint">из registry.md · {total} макетов</span>
    <div class="controls">
      <input class="search" id="search" type="search" placeholder="Поиск по макетам…" aria-label="Поиск по макетам">
      <button class="filter" type="button" data-filter="all" aria-pressed="true">Все <span class="n">{total}</span></button>
      <button class="filter" type="button" data-filter="yes" aria-pressed="false">Согласовано <span class="n">{approved}</span></button>
      <button class="filter" type="button" data-filter="no" aria-pressed="false">На согласовании <span class="n">{pending}</span></button>
    </div>
  </div>
  <nav class="section-nav" aria-label="Разделы">{nav_links}</nav>
</header>
<main>
  <p class="intro"><b>Источник:</b> <code>docs/mockups/registry.md</code>. Страница собирается командой <code>python3 docs/mockups/build_gallery.py</code> — правьте реестр, а не этот файл. Нажмите на изображение, чтобы открыть его крупнее.</p>
  <div class="empty" id="empty">Ничего не найдено.</div>
  {''.join(blocks)}
</main>
<div class="lightbox" id="lightbox" role="dialog" aria-modal="true" aria-label="Просмотр макета">
  <div class="lightbox-inner">
    <img id="lightbox-img" src="" alt="">
    <div class="lightbox-bar">
      <span id="lightbox-title"></span>
      <div class="lightbox-actions">
        <a id="lightbox-open" href="#" target="_blank" rel="noopener">Открыть файл</a>
        <button id="lightbox-close" type="button">Закрыть (Esc)</button>
      </div>
    </div>
  </div>
</div>
<script>
(function () {{
  var search = document.getElementById('search');
  var filters = Array.prototype.slice.call(document.querySelectorAll('.filter'));
  var cards = Array.prototype.slice.call(document.querySelectorAll('.card'));
  var sections = Array.prototype.slice.call(document.querySelectorAll('.section'));
  var empty = document.getElementById('empty');
  var activeFilter = 'all';

  function applyFilter() {{
    var query = search.value.trim().toLowerCase();
    var visibleCount = 0;
    cards.forEach(function (card) {{
      var status = card.getAttribute('data-status');
      var haystack = card.getAttribute('data-search') || '';
      var matchesStatus = activeFilter === 'all' || status === activeFilter;
      var matchesQuery = !query || haystack.indexOf(query) !== -1;
      var visible = matchesStatus && matchesQuery;
      card.classList.toggle('hidden', !visible);
      if (visible) visibleCount += 1;
    }});
    sections.forEach(function (section) {{
      var hasVisible = !!section.querySelector('.card:not(.hidden)');
      section.classList.toggle('hidden', !hasVisible);
    }});
    empty.classList.toggle('visible', visibleCount === 0);
  }}

  filters.forEach(function (button) {{
    button.addEventListener('click', function () {{
      activeFilter = button.getAttribute('data-filter');
      filters.forEach(function (b) {{
        b.setAttribute('aria-pressed', b === button ? 'true' : 'false');
      }});
      applyFilter();
    }});
  }});
  search.addEventListener('input', applyFilter);

  var lightbox = document.getElementById('lightbox');
  var lightboxImg = document.getElementById('lightbox-img');
  var lightboxTitle = document.getElementById('lightbox-title');
  var lightboxOpen = document.getElementById('lightbox-open');
  var lightboxClose = document.getElementById('lightbox-close');

  function openLightbox(button) {{
    lightboxImg.src = button.getAttribute('data-src');
    lightboxImg.alt = button.getAttribute('data-title');
    lightboxTitle.textContent = button.getAttribute('data-title');
    lightboxOpen.href = button.getAttribute('data-src');
    lightbox.classList.add('open');
    lightboxClose.focus();
  }}
  function closeLightbox() {{
    lightbox.classList.remove('open');
    lightboxImg.src = '';
  }}

  document.querySelectorAll('[data-preview]').forEach(function (button) {{
    button.addEventListener('click', function () {{ openLightbox(button); }});
  }});
  lightboxClose.addEventListener('click', closeLightbox);
  lightbox.addEventListener('click', function (event) {{
    if (event.target === lightbox) closeLightbox();
  }});
  document.addEventListener('keydown', function (event) {{
    if (event.key === 'Escape' && lightbox.classList.contains('open')) closeLightbox();
  }});
}})();
</script>
</body>
</html>
"""


def main() -> int:
    if not REGISTRY.exists():
        print(f"Не найден реестр: {REGISTRY}", file=sys.stderr)
        return 1

    sections = parse_registry(REGISTRY.read_text(encoding="utf-8"))
    missing = validate_targets(sections)
    if missing:
        print("В реестре есть ссылки на отсутствующие файлы:", file=sys.stderr)
        for item in missing:
            print(f"  - {item}", file=sys.stderr)
        return 1

    OUTPUT.write_text(render_html(sections), encoding="utf-8")
    total = sum(len(section.mockups) for section in sections)
    print(f"Собрано: {OUTPUT.relative_to(ROOT.parent)} ({total} макетов, {len(sections)} разделов)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
