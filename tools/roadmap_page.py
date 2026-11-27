#!/usr/bin/env python3
"""Builds an interactive, colour-coded roadmap page from ROADMAP.md.

ROADMAP.md stays the source of truth; run this after changing it:
    python3 tools/roadmap_page.py [output.html]
Status colours: To do = orange, Partly done = blue, Done / Built = green (with a "Test on phone" mark).
"""
import html, json, re, sys, os

ROOT = os.path.join(os.path.dirname(__file__), "..")
md = open(os.path.join(ROOT, "ROADMAP.md"), encoding="utf-8").read()


def classify(status):
    s = status.lower()
    if s.startswith("to do"):
        return "todo"
    if s.startswith("overview"):
        return "info"
    if any(k in s for k in ("partly", "basics", "still to do", "later")):
        return "partial"
    return "done"


def inline(t):
    t = html.escape(t, quote=False)
    t = re.sub(r"`([^`]+)`", r"<code>\1</code>", t)
    t = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", t)
    t = re.sub(r"(?<![*\w])\*(?!\s)(.+?)(?<!\s)\*(?!\w)", r"<em>\1</em>", t)
    t = re.sub(r"\[([^\]]+)\]\(#([\w-]+)\)", r'<a href="#\2" data-jump="\2">\1</a>', t)
    t = re.sub(r"\[([^\]]+)\]\((https?://[^)]+)\)", r'<a href="\2" target="_blank" rel="noopener">\1</a>', t)
    return t


def md_to_html(text):
    """Small Markdown subset: ### headings, nested bullets, tables, paragraphs."""
    out, lines, i = [], text.strip("\n").split("\n"), 0
    stack = []  # indent levels of open <ul>

    def close_lists(to=-1):
        while stack and stack[-1] > to:
            out.append("</li></ul>")
            stack.pop()

    while i < len(lines):
        line = lines[i]
        if not line.strip():
            i += 1
            continue
        if line.startswith("|"):
            close_lists()
            rows = []
            while i < len(lines) and lines[i].startswith("|"):
                cells = [c.strip() for c in lines[i].strip().strip("|").split("|")]
                if not all(re.fullmatch(r":?-+:?", c) for c in cells):
                    rows.append(cells)
                i += 1
            t = ['<div class="tbl"><table>']
            for r, cells in enumerate(rows):
                tag = "th" if r == 0 else "td"
                t.append("<tr>" + "".join(f"<{tag}>{inline(c)}</{tag}>" for c in cells) + "</tr>")
            t.append("</table></div>")
            out.append("".join(t))
            continue
        m = re.match(r"^(\s*)(?:[-*]|\d+\.)\s+(.*)$", line)
        if m:
            indent = len(m.group(1))
            if not stack or indent > stack[-1]:
                out.append("<ul>")
                stack.append(indent)
            else:
                close_lists(indent)
                out.append("</li>")
            out.append("<li>" + inline(m.group(2)))
            i += 1
            continue
        if stack and line.startswith(" "):
            out.append(" " + inline(line.strip()))
            i += 1
            continue
        close_lists()
        h = re.match(r"^(#{3,4})\s+(.*)$", line)
        if h:
            out.append(f"<h4>{inline(h.group(2))}</h4>")
        else:
            para = [line.strip()]
            i += 1
            while i < len(lines) and lines[i].strip() and not re.match(r"^(\s*)([-*|#]|\d+\.)", lines[i]):
                para.append(lines[i].strip())
                i += 1
            out.append("<p>" + inline(" ".join(para)) + "</p>")
            continue
        i += 1
    close_lists()
    return "\n".join(out)


# --- Sections: <a id="x"></a> followed by a heading and its body ---------------------------
sections = {}
parts = re.split(r'<a id="([\w-]+)"></a>\s*\n', md)
for k in range(1, len(parts), 2):
    sid, body = parts[k], parts[k + 1]
    # Body runs until the next anchor (already split) — drop the heading line itself.
    lines = body.strip("\n").split("\n")
    title = re.sub(r"^#+\s*", "", lines[0]).strip() if lines and lines[0].startswith("#") else sid
    sections[sid] = {"title": title, "html": md_to_html("\n".join(lines[1:] if lines[0].startswith("#") else lines))}

# --- Index: groups and rows ------------------------------------------------------------------
index = md[md.index("## Index"):md.index('<a id="', md.index("## Index"))]
items, group = [], None
for line in index.split("\n"):
    g = re.match(r"^\*\*(.+)\*\*\s*$", line.strip())
    if g:
        group = g.group(1)
        continue
    r = re.match(r"^\|\s*\[(.+?)\]\(#([\w-]+)\)\s*\|\s*(.*?)\s*\|\s*(.*?)\s*\|\s*$", line)
    if r and group:
        title, sid, status, est = r.groups()
        cls = classify(status)
        items.append({
            "group": group, "title": title, "id": sid, "status": status, "cls": cls,
            "test": cls in ("done", "partial") and "to test" in status.lower(),
            "estimate": est.replace(" *", "").strip(), "rough": est.strip().endswith("*"),
            "body": sections.get(sid, {}).get("html", ""),
        })


def low_high(est):
    """First range in an estimate, in millions of tokens (None when there's no number)."""
    m = re.search(r"~?(\d+(?:\.\d+)?)(?:\s*[–-]\s*(\d+(?:\.\d+)?))?M", est)
    if not m:
        return None
    lo = float(m.group(1)); hi = float(m.group(2) or m.group(1))
    return [lo, hi]


for it in items:
    it["range"] = low_high(it["estimate"]) if it["cls"] in ("todo", "partial") else None

template = open(os.path.join(os.path.dirname(__file__), "roadmap_template.html"), encoding="utf-8").read()
page = template.replace("/*__DATA__*/[]", json.dumps(items, ensure_ascii=False))
out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "docs", "roadmap.html")
open(out, "w", encoding="utf-8").write(page)
print(f"{len(items)} items -> {out}")
