#!/usr/bin/env python3
"""Baut die Produktdatei für die Suche beim Tippen (Supermarkt-Produkte) aus Open Food Facts.

  curl -s https://openfoodfacts-ds.s3.eu-west-3.amazonaws.com/openfoodfacts-products.jsonl.gz | gunzip \
    | python3 scripts/build_products.py extract auszug.tsv        # 14 GB, braucht `pip install orjson`
  python3 scripts/build_products.py build auszug.tsv produkte/    # -> produkte.tsv.gz, produkte.json

Quelle: Open Food Facts (openfoodfacts.org), Open Database License (ODbL) 1.0. Der Auszug steht unter derselben
Lizenz und muss öffentlich ladbar bleiben. BLS-Daten nicht hineinmischen: andere Lizenz.
"""
import datetime, gzip, hashlib, json, math, os, re, sys, unicodedata

TEXT = ['code', 'product_name_de', 'product_name', 'lang', 'brands', 'stores', 'quantity', 'product_quantity',
        'product_quantity_unit', 'serving_size', 'serving_quantity', 'serving_quantity_unit', 'unique_scans_n',
        'last_modified_t', 'last_image_t']
NUTR = ['energy-kcal', 'energy-kj', 'energy', 'proteins', 'fat', 'carbohydrates', 'sugars', 'fiber', 'alcohol', 'polyols']
COLS = TEXT + ['categories', 'per', 'preparation'] + NUTR + ['source']


def extract(out):
    import orjson
    clean = lambda v: ' '.join(str(v if v is not None else '').split())
    with open(out, 'w', encoding='utf-8') as o:
        for line in sys.stdin.buffer:
            if b'"en:germany"' not in line:
                continue
            try:
                r = orjson.loads(line)
            except ValueError:
                continue
            if 'en:germany' not in (r.get('countries_tags') or []):
                continue
            s = (r.get('nutrition') or {}).get('aggregated_set') or {}
            n = s.get('nutrients') or {}
            o.write('\t'.join([clean(r.get(x)) for x in TEXT]
                              + [clean(','.join(r.get('categories_tags') or [])), clean(s.get('per')), clean(s.get('preparation'))]
                              + [clean((n.get(x) or {}).get('value')) for x in NUTR]
                              + [clean((n.get('proteins') or {}).get('source'))]) + '\n')


# Eigenmarken, die es nur bei diesem Händler gibt; mehrdeutige Namen („Gourmet“, „River“, „Grafschafter“) fehlen absichtlich
OWN = {
    'L': 'lidl|milbona|vitasia|solevita|italiamo|combino|alesto|freeway|chef select|dulano|crownfield|belbake|snack day|'
         'fin carre|bellarom|vemondo|sondey|mcennedy|kania|freshona|baresa|harvest basket|trattoria alfredo|'
         'lupilu|metzgerfrisch|culinea|ocean sea|favorina|j d gross|mister choc|gelatelli|saskia|el tequito|'
         'golden sun|eridanous|tastino|confiserie firenze|sol mar',
    'A': 'aldi|aldi sud|aldi nord|aldi sports|milsani|moser roth|gut bio|nur nur natur|trader joe s|knusperone|choceur|'
         'cucina nobile|mamma mancini|meine metzgerei|mein veggie tag|hofburger|farmer naturals|landfreude|sweet land|'
         'goldahren|grandessa|back family|lyttos|asia green garden|biscotto|rio d oro|le gusto|kings crown|'
         'quellbrunn|wonnemeyer|gut drei eichen|almare|alpenmark|all seasons|sun snacks|wiesgart',
    'R': 'rewe|ja|rewe bio|rewe beste wahl|rewe feine welt|rewe to go|rewe regional|rewe frei von|wilhelm brandenburg',
    'P': 'penny|penny ready|penny ready to go|penny to go|penny markt|food for future|naturgut|natur gut|douceur|best moments|muhlenhof|'
         'san fabio|rios|backerkronung|chocola|covo|milprima|gustoria|marktliebe|marktliebe regional|taste of asia|berida|orto mio|puda|'
         'greenland|simply sunny|mitakos|almtaler|wurz co|mike mitchell s',
    'N': 'netto|netto md|netto marken discount|biobio|gutes land|hofmaier|lieblings|beste ernte|mondo italiano|clarkys|genusswelt|'
         'genuss welt|biscoteria|santa claus in town|cafet|romanza|ice fantasy|sea gold|seagold|schokoliebe|korn muhle|kornmuhle|'
         'backfee|stardrink|markttag|markt tag|gut ponholz|frija|carat|leichter genuss|gourmeat|pote|satori|premieur|grandiso|'
         'botato|viva vital|symphonie|captains tea',
    'E': 'edeka|edeka bio|edeka herzstucke|edeka herzstuck|edeka genussmomente|edeka heimatliebe|edeka regional|edeka sudwest|edeka italia|edeka my veggie|'
         'gut gunstig|gut und gunstig|edeka gut gunstig|gut gunstig edeka|edeka gut und gunstig|herzstucke|herzstuck|genussmomente|booster|elkos',
}
OWN = {k: set(v.split('|')) for k, v in OWN.items()}
SPELL = {'ja': 'ja!', 'lidl': 'Lidl', 'aldi': 'Aldi', 'aldi sud': 'Aldi', 'aldi nord': 'Aldi', 'rewe': 'Rewe', 'rewe bio': 'Rewe Bio',
         'rewe beste wahl': 'Rewe Beste Wahl', 'rewe feine welt': 'Rewe Feine Welt', 'rewe to go': 'Rewe to go',
         'penny': 'Penny', 'netto': 'Netto', 'netto md': 'Netto', 'netto marken discount': 'Netto', 'biobio': 'BioBio',
         'edeka': 'Edeka', 'edeka bio': 'Edeka Bio', 'edeka herzstucke': 'Edeka Herzstücke', 'edeka herzstuck': 'Edeka Herzstücke', 'herzstucke': 'Edeka Herzstücke',
         'herzstuck': 'Edeka Herzstücke', 'genussmomente': 'Edeka Genussmomente', 'gut gunstig': 'Gut & Günstig', 'gut und gunstig': 'Gut & Günstig',
         'edeka gut gunstig': 'Gut & Günstig', 'gut gunstig edeka': 'Gut & Günstig', 'edeka gut und gunstig': 'Gut & Günstig'}
# „Netto“ meint fast immer Netto Marken-Discount; der andere Netto im Norden lässt sich in den Daten nicht trennen
CHAIN = {'L': 'lidl', 'A': 'aldi', 'R': 'rewe', 'P': 'penny', 'N': 'netto', 'E': 'edeka'}
chains = set(CHAIN.values()) | {'aldi sud', 'aldi nord', 'netto md', 'netto marken discount'}
DRINK = re.compile(r'en:(beverages|milks?|plant-based-milk|juices|waters|sodas|beers|wines|smoothies)\b')
SWEET = re.compile(r'en:(chewing-gum|candies|sweeteners|sugar-free|confectioneries|dietary-supplements)')


def fold(s):
    s = unicodedata.normalize('NFD', s.lower().replace('ß', 'ss'))
    return ' '.join(re.findall('[a-z0-9]+', ''.join(c for c in s if ord(c) < 0x300)))


def num(x):
    try:
        v = float(x)
        return v if math.isfinite(v) else None
    except ValueError:
        return None


def latin(s):
    s = s.translate(str.maketrans({'’': "'", '‘': "'", '´': "'", '`': "'", '“': '"', '”': '"', '„': '"', '–': '-', '—': '-', '…': '...', '™': '', '®': '', '℮': '', '\u200b': ''}))
    s = s.replace('&quot;', '"').replace('&amp;', '&').replace('&#39;', "'")
    b = unicodedata.normalize('NFC', s).encode('latin-1', 'ignore').decode('latin-1')
    b = ''.join(c for c in b if c >= ' ' and not '\x7f' <= c <= '\x9f')
    return ' '.join(b.split()).strip(' ,;-')


def nice(name):
    """GESCHRIENE Namen lesbar machen, Abkürzungen wie „XXL“ bleiben."""
    letters = [c for c in name if c.isalpha()]
    if len(letters) > 4 and sum(c.isupper() for c in letters) > 0.8 * len(letters):
        name = ' '.join(w if len(w) <= 3 else w[:1] + w[1:].lower() for w in name.split())
    return name[:1].upper() + name[1:]


def values(r):
    """(kcal, Eiweiß, Kohlenhydrate, Fett, Zucker) je 100 g; None, wenn etwas fehlt oder nicht zusammenpasst."""
    if r['per'] not in ('100g', '100ml') or r['preparation'] not in ('', 'as_sold') or r['source'] == 'estimate':
        return None
    kcal, kj = num(r['energy-kcal']), num(r['energy-kj']) or num(r['energy'])
    if kcal is None and kj is not None:
        kcal = kj / 4.184
    p, c, f = num(r['proteins']), num(r['carbohydrates']), num(r['fat'])
    if None in (kcal, p, c, f) or min(kcal, p, c, f) < 0 or kcal > 910 or p + c + f > 105:
        return None
    alc = num(r['alcohol']) or 0
    expect = 4 * p + 4 * c + 9 * f + 2 * (num(r['fiber']) or 0) - 1.6 * (num(r['polyols']) or 0)
    if not alc and 'en:alcoholic-beverages' not in r['categories']:
        off = abs(kcal - expect) > max(25, 0.25 * max(kcal, expect))
        # Süßstoffe und Zuckeralkohole haben weniger kcal, als die Kohlenhydrate vermuten lassen
        if off and not (kcal < expect and SWEET.search(r['categories'])):
            return None
    s = num(r['sugars']) or 0
    return kcal, p, c, f, s if 0 <= s <= c + 0.5 else 0


def amount(value, unit, lo, hi):
    v = num(value)
    return v if v is not None and unit in ('', 'g', 'ml') and lo <= v <= hi else 0


def build(src, out):
    items, seen, stats = {}, 0, {'ohne Namen': 0, 'ohne brauchbare Werte': 0, 'unlesbar': 0}
    newest = 0
    for line in open(src, encoding='utf-8'):
        cells = line.rstrip('\n').split('\t')
        if len(cells) != len(COLS):
            stats['unlesbar'] += 1
            continue
        r = dict(zip(COLS, cells))
        seen += 1
        newest = max(newest, int(num(r['last_modified_t']) or 0))
        german = bool(r['product_name_de']) or r['lang'] == 'de'
        name = latin(r['product_name_de'] or r['product_name'])[:80].strip()
        if len(re.findall('[A-Za-zÀ-ÿ]', name)) < 3 or not r['code'].isdigit():
            stats['ohne Namen'] += 1
            continue
        v = values(r)
        if v is None:
            stats['ohne brauchbare Werte'] += 1
            continue
        brands = [b for b in (latin(re.sub(r'\((lidl|aldi|rewe|penny|netto|edeka)[^)]*\)|(?<=\S)\s*(-|\bby|\bvon)\s*(penny|netto|edeka)$', '', b.strip(), flags=re.I)) for b in r['brands'].split(',')) if b]
        keys = {fold(b) for b in r['brands'].split(',')} | {fold(b) for b in brands}
        # auch „Milbona (Lidl)“ und „Aldi, Trader Joe's“; das Feld „Geschäfte“ hilft bei Fremdmarken
        shops = ''.join(k for k in CHAIN if keys & OWN[k] or any(CHAIN[k] in b.split() for b in keys)
                        or CHAIN[k] in fold(r['stores']).split())
        # Eigenmarke vor Hersteller („ja!“ statt „Huber“), Händlername nur, wenn es sonst nichts gibt
        shown = next((b for b in brands if any(fold(b) in OWN[k] for k in CHAIN) and fold(b) not in chains), None) or next(
            (b for b in brands if not set(fold(b).split()) & chains), brands[0] if brands else '')
        shown = SPELL.get(fold(shown)) or nice(shown)[:30].strip()
        # nur aus Zahlen bestehende Größen am Ende sind Beiwerk: „Skyr Natur 500g“
        name = re.sub(r'[\s,-]+\d+([.,]\d+)?\s?(g|kg|ml|l|cl)$', '', name, flags=re.I) or name
        name = re.sub(r'^(aldi( nord| süd)?|lidl|rewe|penny|netto|edeka)[\s:,/-]+(?=\S{3})', '', name, flags=re.I)
        scans = int(num(r['unique_scans_n']) or 0)
        if not scans and not shops:
            continue
        rank = math.log2(1 + scans) + (2 if shops else 0) + (3 if german else 0)
        liquid = r['product_quantity_unit'] == 'ml' or r['per'] == '100ml' or (r['product_quantity_unit'] != 'g' and bool(DRINK.search(r['categories'])))
        serving = amount(r['serving_quantity'], r['serving_quantity_unit'], 2, 1000)
        pack = amount(r['product_quantity'], r['product_quantity_unit'], 5, 5000)
        # „100 g“ ist fast immer nur die Bezugsmenge der Tabelle, keine Portion
        if serving == 100 or (pack and serving > pack):
            serving = 0
        item = (rank, r['code'].lstrip('0'), nice(name), shown, shops, v, serving, pack, liquid)
        key = (fold(name), fold(shown), round(v[0] / 15))
        if key not in items or items[key][0] < rank:
            items[key] = item
    rows = sorted(items.values(), key=lambda i: (-i[0], i[1]))
    f1 = lambda x: ('%.1f' % x).rstrip('0').rstrip('.')
    day = datetime.datetime.fromtimestamp(newest, datetime.timezone.utc).date().isoformat()
    text = f'#healthbuddy-produkte\t1\t{day}\t{len(rows)}\tQuelle: Open Food Facts, Lizenz ODbL 1.0\n' + ''.join(
        '\t'.join([code, name.replace('\t', ' '), brand, shops, *map(f1, v), f1(s) if s else '', f1(p) if p else '', '1' if liq else '']) + '\n'
        for _, code, name, brand, shops, v, s, p, liq in rows)
    os.makedirs(out, exist_ok=True)
    data = gzip.compress(text.encode('latin-1'), 9, mtime=0)
    open(f'{out}/produkte.tsv.gz', 'wb').write(data)
    info = {'date': day, 'count': len(rows), 'size': len(data), 'sha256': hashlib.sha256(data).hexdigest()}
    json.dump(info, open(f'{out}/produkte.json', 'w'))
    print(seen, 'Produkte in Deutschland,', stats, info, {k: sum(k in r[4] for r in rows) for k in CHAIN})


if __name__ == '__main__':
    extract(sys.argv[2]) if sys.argv[1] == 'extract' else build(sys.argv[2], sys.argv[3])
