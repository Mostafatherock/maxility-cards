#!/usr/bin/env python3
"""Adds or replaces app texts in every language at once.

Input: a JSON file {"key": {"en": "...", "de": "...", "zh-Hans": "...", ...}, ...}
Language codes are the res folder suffixes without "values-" ("de", "pt-rBR", "b+zh+Hans"),
or the short forms "zh-Hans" / "zh-Hant" / "pt-BR". English ("en") goes to res/values.
A key whose "en" is missing is only written to the languages given.
Run: python3 tools/add_strings.py new_strings.json, then python3 tools/check_translations.py
"""
import json, os, re, sys
from xml.sax.saxutils import escape

RES = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
ALIASES = {"zh-Hans": "b+zh+Hans", "zh-Hant": "b+zh+Hant", "pt-BR": "pt-rBR"}

def folder(lang):
    if lang == "en":
        return os.path.join(RES, "values")
    return os.path.join(RES, "values-" + ALIASES.get(lang, lang))

def android_escape(text):
    t = escape(text)
    t = t.replace("'", "\\'").replace('"', '\\"')
    if t.startswith("@") or t.startswith("?"):
        t = "\\" + t
    return t

def put(path, key, value):
    src = open(path, encoding="utf-8").read()
    line = f'    <string name="{key}">{android_escape(value)}</string>'
    pat = re.compile(r'^[ \t]*<string name="' + re.escape(key) + r'"[^>]*>.*?</string>[ \t]*$', re.M | re.S)
    if pat.search(src):
        src = pat.sub(lambda _: line, src, count=1)
    else:
        src = src.replace("</resources>", line + "\n</resources>")
    open(path, "w", encoding="utf-8").write(src)

def main():
    data = json.load(open(sys.argv[1], encoding="utf-8"))
    for key, langs in data.items():
        for lang, value in langs.items():
            path = os.path.join(folder(lang), "strings.xml")
            if not os.path.exists(path):
                sys.exit(f"no strings.xml for language {lang!r} ({path})")
            put(path, key, value)
    print(f"{len(data)} texts written")

main()
