#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""One-off/regenerable conversion of the family's original prayer sources into
the app's assets.

  psalm119.json          22 stanzas of Psalm 119 keyed by the (base) Hebrew
                         letter, normalized to the style used in the family's
                         printed booklets (no commas, maqaf -> space, verse end
                         is sof-pasuq).
  prayer_male.mu         templates cut from male-sample.mu / female-sample.mu
  prayer_female.mu       with the personal parts replaced by tokens:
                           {name}               the deceased's name
                           {acrostic:name}      acrostic block for the name
                           {acrostic:neshama}   acrostic block for "נשמה"

Usage: tools/build_texts.py [TEXTS_DIR]   (default ~/hd/texts)
"""
import json, os, re, sys

texts = sys.argv[1] if len(sys.argv) > 1 else os.path.expanduser('~/hd/texts')
out = os.path.join(os.path.dirname(__file__), '..', 'app', 'src', 'main', 'assets')
os.makedirs(out, exist_ok=True)

FINALS = {'ך': 'כ', 'ם': 'מ', 'ן': 'נ', 'ף': 'פ', 'ץ': 'צ'}

# ---------------------------------------------------------------- psalm 119
src = open(os.path.join(texts, 'male-sample/telilim-kof-yud-tet.mu'), encoding='utf-8').read()
stanzas = {}
order = []
for block in re.split(r'\n\s*\n', src):
    verses = []
    for line in block.splitlines():
        m = re.match(r'^[א-ת]+\s{2}(.*)$', line)
        if not m:
            continue
        v = m.group(1)
        v = v.replace('--', ' ').replace('-', ' ').replace(',', '')
        v = re.sub(r'\s+', ' ', v).strip()
        v = v.rstrip('.:').rstrip() + '׃' if v[-1] in '.:' else v
        v = v.replace(':', '׃')
        verses.append(v)
    if not verses:
        continue
    letter = verses[0][0]
    letter = FINALS.get(letter, letter)
    assert letter not in stanzas, letter
    stanzas[letter] = ' '.join(verses)
    order.append(letter)
assert len(order) == 22 and order == list('אבגדהוזחטיכלמנסעפצקרשת'), order
json.dump({'letters': order, 'stanzas': stanzas}, open(os.path.join(out, 'psalm119.json'), 'w', encoding='utf-8'),
          ensure_ascii=False, indent=1)

# ---------------------------------------------------------------- templates
DROPCAP = '<span face="Frank Ruehl CLM" weight="Bold" size="x-large">'

def to_template(path, name_variants, title_re, name_heading_re):
    lines = open(path, encoding='utf-8').read().split('\n')
    # female wraps everything in one outer span: drop it
    if lines[0].startswith('<span face="Frank Ruehl CLM" size='):
        lines = lines[1:]
        while lines[-1].strip() in ('', '</span>'):
            if lines.pop().strip() == '</span>':
                break
    res = []
    i = 0
    state = None
    while i < len(lines):
        ln = lines[i]
        plain = re.sub('<[^>]*>', '', ln)
        if 'אתיות נשמה' in plain and 'משנה' not in plain:
            state = 'neshama_pending'; res.append(ln); i += 1; continue
        if re.match(name_heading_re, plain):
            state = 'name_pending'
            ln = re.sub(r'(שם הנפטרת?) ?"?[^<"]*"?(</span>)', lambda m: m.group(1) + ' ' + '{name}' + m.group(2), ln)
            res.append(ln); i += 1; continue
        if state in ('name_pending', 'neshama_pending'):
            if ln.startswith(DROPCAP) or ln.strip() == '':
                if ln.startswith(DROPCAP):
                    # swallow the whole acrostic block, emit the token once
                    tok = '{acrostic:name}' if state == 'name_pending' else '{acrostic:neshama}'
                    res.append(tok)
                    while i < len(lines) and (lines[i].startswith(DROPCAP) or lines[i].strip() == ''):
                        i += 1
                    state = None
                    continue
                res.append(ln); i += 1; continue
            state = None
        # the name inside the hashkava paragraph is the only <b>..</b> in the sources
        ln = re.sub(r'<b>[^<]*</b>', '<b>{name}</b>', ln)
        ln = re.sub(title_re[0], title_re[1], ln)
        res.append(ln); i += 1
    txt = '\n'.join(res)
    txt = re.sub(r'(<span[^>]*>)[ \t]+', r'\1', txt)  # no stray leading spaces inside spans
    txt = re.sub(r'\n{3,}', '\n\n', txt).strip() + '\n'
    return txt

male = to_template(os.path.join(texts, 'male-sample/male-sample.mu'),
                   [],
                   (r'(לעלוי נשמת הנפטר) פלוני בן פלונית', r'\1 {name}'),
                   r'^שם הנפטר ')
female = to_template(os.path.join(texts, 'female-sample/female-sample.mu'),
                     [],
                     (r'(לעלוי נשמת הנפטרת)\s+אלה בת אלמוני', r'\1 {name}'),
                     r'^שם הנפטרת ')
for nm, t in (('prayer_male.mu', male), ('prayer_female.mu', female)):
    assert '{acrostic:name}' in t and '{acrostic:neshama}' in t and '{name}' in t, nm
    for bad in ('פלוני', 'פלונית', 'אלה', 'אלמוני', 'אֵלָה', 'אַלְמוֹנִי'):
        assert bad not in t, (nm, bad)
    open(os.path.join(out, nm), 'w', encoding='utf-8').write(t)
print('ok', order)
