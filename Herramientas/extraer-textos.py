#!/usr/bin/env python3
"""Lista los textos en inglés de las dos apps (claves de translations.json) y dice cuáles faltan por traducir.
Uso: python3 Herramientas/extraer-textos.py [--json]"""
import re, glob, json, os, sys
here = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "Shared")
root = os.path.dirname(here)
lit = r'"((?:[^"\\]|\\.)*)"'
pats = [re.compile(r'\bTF?\(\s*' + lit + r'\s*,\s*' + lit, re.S),
        re.compile(r'\bes:\s*' + lit + r'\s*,\s*en:\s*' + lit, re.S)]
files = glob.glob(f"{root}/Apple/App/*.swift") + glob.glob(f"{root}/Android/app/src/main/java/**/*.kt", recursive=True) + glob.glob(f"{root}/Escritorio/**/*.cs", recursive=True)
keys = {}
for f in files:
    src = open(f, encoding="utf-8").read()
    for p in pats:
        for es, en in p.findall(src):
            en = en.encode().decode("unicode_escape").encode("latin1").decode("utf-8") if "\\" in en else en
            keys.setdefault(en, es)
# Lugares (Android usa el mismo texto en bank(...)/Place(...))
table = json.load(open(f"{here}/translations.json", encoding="utf-8"))
langs = ["fr", "de", "it", "pt", "ru"]
missing = [k for k in keys if any(l not in table.get(k, {}) for l in langs)]
if "--json" in sys.argv:
    print(json.dumps({k: keys[k] for k in missing}, ensure_ascii=False, indent=0))
else:
    print(f"{len(keys)} textos, {len(missing)} sin traducir")
