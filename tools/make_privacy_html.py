#!/usr/bin/env python3
"""Generuje publiczną stronę polityki prywatności (`docs/privacy.html`) z `privacy.md`.

Strona jest samodzielna: bez zewnętrznych CSS/JS/fontów, z nawigacją językową PL/EN.
Użycie:  python tools/make_privacy_html.py
"""

from __future__ import annotations

import html
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def inline(text: str) -> str:
    text = html.escape(text)
    text = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", text)
    text = re.sub(r"`(.+?)`", r"<code>\1</code>", text)
    text = re.sub(r"\[(.+?)\]\((.+?)\)", r'<a href="\2">\1</a>', text)
    return text


def anchors_for(heading: str) -> str:
    """Id sekcji językowych, żeby nawigacja mogła do nich skoczyć."""
    normalized = heading.strip().lower()
    if normalized.startswith("polski"):
        return "polski"
    if normalized.startswith("english"):
        return "english"
    return ""


def convert(markdown: str) -> str:
    """Konwersja Markdown → HTML z obsługą zawijanych linii (akapity i punkty list)."""
    out: list[str] = []
    paragraph: list[tuple[str, bool]] = []
    items: list[str] = []
    current_item: str | None = None

    def flush_paragraph() -> None:
        nonlocal paragraph
        if paragraph:
            parts: list[str] = []
            for index, (text, hard_break) in enumerate(paragraph):
                parts.append(inline(text))
                if hard_break and index < len(paragraph) - 1:
                    parts.append("<br>")
                elif index < len(paragraph) - 1:
                    parts.append(" ")
            out.append("<p>" + "".join(parts) + "</p>")
            paragraph = []

    def flush_list() -> None:
        nonlocal items, current_item
        if current_item is not None:
            items.append(current_item)
            current_item = None
        if items:
            out.append("<ul>" + "".join(f"<li>{inline(item)}</li>" for item in items) + "</ul>")
            items = []

    def flush() -> None:
        flush_paragraph()
        flush_list()

    for raw in markdown.splitlines():
        hard_break = raw.endswith("  ")
        line = raw.strip()
        if not line:
            flush()
            continue
        if line == "---":
            flush()
            out.append("<hr>")
            continue
        heading = re.match(r"^(#{1,3})\s+(.*)$", line)
        if heading:
            flush()
            level = len(heading.group(1))
            text = heading.group(2)
            anchor = anchors_for(text) if level == 2 else ""
            id_attr = f' id="{anchor}"' if anchor else ""
            out.append(f"<h{level}{id_attr}>{inline(text)}</h{level}>")
            continue
        if line.startswith("- "):
            flush_paragraph()
            if current_item is not None:
                items.append(current_item)
            current_item = line[2:].strip()
            continue
        # Linia kontynuacji: dopisujemy do punktu listy albo do akapitu.
        if current_item is not None:
            current_item += " " + line
        else:
            paragraph.append((line, hard_break))
    flush()
    return "\n".join(out)


def main() -> None:
    markdown = (ROOT / "privacy.md").read_text(encoding="utf-8")
    body = convert(markdown)

    page = f"""<!DOCTYPE html>
<html lang="pl">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>MIKR.US Manager — Polityka prywatności / Privacy Policy</title>
<meta name="description" content="Polityka prywatności aplikacji MIKR.US Manager (PL/EN).">
<style>
  :root {{ color-scheme: dark; --bg:#0B0C0E; --surface:#131418; --border:#26272E; --text:#E7E7EC; --muted:#C9C9D2; --accent:#EE7225; }}
  * {{ box-sizing: border-box; }}
  html {{ scroll-behavior: smooth; }}
  body {{ margin:0; background:var(--bg); color:var(--text); font:16px/1.65 Inter, -apple-system, "Segoe UI", Roboto, Arial, sans-serif; }}
  nav {{ position:sticky; top:0; z-index:10; display:flex; align-items:center; gap:10px; padding:10px 16px;
         background:rgba(11,12,14,.92); backdrop-filter:blur(10px); border-bottom:1px solid var(--border); }}
  nav .brand {{ font-weight:700; font-size:14px; letter-spacing:.2px; margin-right:auto; white-space:nowrap; }}
  nav a {{ color:var(--muted); text-decoration:none; font-size:14px; padding:7px 12px; border-radius:100px; border:1px solid transparent; }}
  nav a:hover {{ color:var(--text); border-color:var(--border); }}
  nav a.back {{ color:var(--accent); }}
  main {{ max-width:780px; margin:0 auto; padding:28px 20px 90px; }}
  h1 {{ font-size:27px; line-height:1.25; margin:0 0 6px; }}
  h2 {{ font-size:21px; margin:42px 0 10px; color:var(--accent); scroll-margin-top:70px; }}
  h3 {{ font-size:17px; margin:26px 0 8px; }}
  p, li {{ color:var(--muted); }}
  strong {{ color:#fff; }}
  code {{ background:#17181D; padding:1px 5px; border-radius:5px; font-size:14px; }}
  a {{ color:var(--accent); }}
  ul {{ padding-left:22px; }}
  hr {{ border:0; border-top:1px solid var(--border); margin:34px 0; }}
  .badge {{ display:inline-block; margin:0 0 18px; padding:4px 10px; border:1px solid var(--accent); border-radius:100px;
            color:var(--accent); font-size:13px; }}
  footer {{ margin-top:48px; padding-top:18px; border-top:1px solid var(--border); color:#8F8F9A; font-size:13px; }}
  @media (max-width:420px) {{ nav .brand {{ display:none; }} main {{ padding-top:18px; }} }}
</style>
</head>
<body>
<nav aria-label="Wybór języka / Language">
  <span class="brand">MIKR.US Manager</span>
  <a href="#polski">Polski</a>
  <a href="#english">English</a>
  <a class="back" href="#top">↑ Góra</a>
</nav>
<main id="top">
<div class="badge">MIKR.US Manager · dev.kkucharski.mikrusmanager</div>
{body}
<footer>
  MIKR.US Manager — aplikacja nieoficjalna, niepowiązana z mikr.us ·
  kontakt: <a href="mailto:kkucharski.dev@gmail.com">kkucharski.dev@gmail.com</a>
</footer>
</main>
</body>
</html>
"""
    target = ROOT / "docs" / "privacy.html"
    target.write_text(page, encoding="utf-8")
    print(f"Zapisano {target} ({len(page)} B)")


if __name__ == "__main__":
    main()
