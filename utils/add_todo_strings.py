#!/usr/bin/env python3
"""Add the entries missing from a TopoDroid translation, as TODO comments.

Usage (from the repository root):
    python3 add_todo_strings.py ru              # update int18/values-ru
    python3 add_todo_strings.py ru --dry-run    # only report
Handles strings.xml, array.xml and plurals.xml. An entry is copied from English as
    <!-- TODO string name="x">English text</string -->
"""
import argparse
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

TAGS = r"(?:string-array|integer-array|plurals|string)"
COMMENT = re.compile(r"<!--.*?-->", re.S)
# an active element: <tag name="x" ...>...</tag> or <tag name="x" .../>
ELEMENT = re.compile(
    r'<(%s)\s+name="([^"]+)"[^>]*?(?:/>|(?<!/)>(?:<!\[CDATA\[.*?\]\]>|.)*?</\1\s*>)' % TAGS, re.S)
# a pending entry already in the translation
TODO = re.compile(r'<!--\s*TODO\s+%s\s+name="([^"]+)"' % TAGS)


def read(path):
    with open(path, encoding="utf-8", newline="") as f:
        return f.read()


def mask_comments(text):
    """Blank out comments, keeping every character position."""
    return COMMENT.sub(lambda m: " " * len(m.group()), text)


def english_entries(text):
    """(name, source text) of each translatable entry, in file order."""
    masked = mask_comments(text)
    for m in ELEMENT.finditer(masked):
        source = text[m.start():m.end()]
        if 'translatable="false"' in source.split(">", 1)[0]:
            continue
        yield m.group(2), source


def as_todo(source, newline):
    source = COMMENT.sub("", source)                  # comments cannot be nested
    source = re.sub(r"[ \t]*\r?\n(?:[ \t]*\r?\n)+", "\n", source)
    source = re.sub(r"-(?=-)", "&#45;", source)       # "--" is illegal in a comment
    source = source.replace("\r\n", "\n").replace("\n", newline)
    if source.endswith("/>"):
        return "<!-- TODO " + source[1:] + " -->"
    end = source.rindex("</")
    return "<!-- TODO " + source[1:end] + source[end:-1].rstrip() + " -->"


def positions(text):
    """name -> end offset of its entry (active or TODO) in the translation."""
    found = {}
    for m in COMMENT.finditer(text):
        todo = TODO.match(m.group())
        if todo:
            found[todo.group(1)] = m.end()
    for m in ELEMENT.finditer(mask_comments(text)):
        found[m.group(2)] = m.end()
    return found


def process(english, translation, dry_run):
    en_text, text = read(english), read(translation)
    newline = "\r\n" if "\r\n" in text else "\n"
    present = positions(text)
    body_start = re.search(r"<resources[^>]*>", text).end()

    inserts = {}                                      # offset -> new entries
    missing = []
    anchor = body_start
    for name, source in english_entries(en_text):
        if name in present:
            anchor = present[name]
            continue
        eol = text.find("\n", anchor)                 # go after the anchor's line
        close = text.rfind("</resources>")
        offset = eol + 1 if 0 <= eol < close else close
        inserts.setdefault(offset, []).append("  " + as_todo(source, newline) + newline)
        missing.append(name)

    for offset in sorted(inserts, reverse=True):
        text = text[:offset] + "".join(inserts[offset]) + text[offset:]

    ET.fromstring(text.encode("utf-8"))               # never write broken XML
    if missing and not dry_run:
        with open(translation, "w", encoding="utf-8", newline="") as f:
            f.write(text)
    return missing


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("lang", help="language code, e.g. ru")
    ap.add_argument("--root", default=".", help="repository root (default: .)")
    ap.add_argument("--dry-run", action="store_true", help="do not write files")
    args = ap.parse_args()

    root = Path(args.root)
    target = root / "int18" / ("values-" + args.lang)
    if not target.is_dir():
        sys.exit("not found: %s" % target)
    for name in ("strings.xml", "array.xml", "plurals.xml"):
        english, translation = root / "res" / "values" / name, target / name
        if not translation.exists():
            print("%s: no translation file, skipped" % name)
            continue
        missing = process(english, translation, args.dry_run)
        print("%s: %d missing%s" % (name, len(missing), " (not written)" if args.dry_run else ""))
        for key in missing:
            print("    " + key)


if __name__ == "__main__":
    main()
