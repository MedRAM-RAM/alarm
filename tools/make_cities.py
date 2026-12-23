#!/usr/bin/env python3
"""Writes app/src/main/assets/cities.txt, the cities the app can work Fajr out for.

    python3 tools/make_cities.py <folder>

The folder holds cities500.txt, cities5000.txt, admin1CodesASCII.txt and alternateNamesV2.txt from
https://download.geonames.org/export/dump/ (CC BY 4.0). An optional wikidata.json there, {"geonames id": "Arabic label"},
fills in names GeoNames has no Arabic for (Wikidata, CC0, property P1566). city_names.txt beside this file goes first.
"""
import collections, json, os, re, sys

ARAB = 'MA DZ TN LY EG SD SA AE KW QA BH OM YE IQ SY LB JO PS MR EH SO DJ KM'.split()
PARTS_OF_CITIES = {'PPLX', 'PPLQ', 'PPLH', 'PPLW', 'PPLCH'}
SIZES = [1_000_000, 300_000, 100_000, 50_000, 20_000, 10_000, 0]
JERUSALEM = '281184'
# "Governorate of", "village of" and the like. "City of" is part of some names in the Arab countries only.
KINDS = 'محافظة|ولاية|قرية|بلدية|دائرة|جماعة|إقليم|قضاء|مديرية|منطقة|بلدة|ناحية'

folder = sys.argv[1]


def rows(name):
    path = os.path.join(folder, name)
    return (line.rstrip('\n').split('\t') for line in open(path, encoding='utf-8')) if os.path.exists(path) else ()


def arabic(name, country):
    """The name if it is one in plain Arabic letters, without what stands in brackets behind it."""
    name = re.sub(r'\s*[(（].*', '', name).split('،')[0].strip()
    name = re.sub(f"^({KINDS if country in ARAB else KINDS + '|مدينة'}) ", '', name)
    name = re.sub('[\u200e\u200f\u064b-\u0650\u0652]', '', name)
    return name if re.fullmatch('[\u0621-\u064a\u0651\u067e\u0686\u06a4\u06af\u06ad\\- ]{2,40}', name) else ''


names = collections.defaultdict(list)
for row in rows('alternateNamesV2.txt'):
    if row[2] == 'ar' and '1' not in row[6:8]:
        names[row[1]].append((row[4] != '1', row[3]))
here = os.path.dirname(os.path.abspath(__file__))
# Names both sources lack or have wrong, of larger cities: "country|GeoNames name|Arabic name".
own = {tuple(line.split('|')[:2]): line.strip().split('|')[2] for line in open(os.path.join(here, 'city_names.txt'), encoding='utf-8')}
labels = json.load(open(os.path.join(folder, 'wikidata.json'))) if os.path.exists(os.path.join(folder, 'wikidata.json')) else {}
regions = {row[0]: row[2] for row in rows('admin1CodesASCII.txt')}


def name_of(id, country):
    marked, others = ([name for rest, name in names[id] if rest == kind] for kind in (False, True))
    # Outside the Arab countries the marked names are often old ones, like مجريط for Madrid.
    known = marked + [labels.get(id, '')] + others if country in ARAB else others + marked + [labels.get(id, '')]
    return next(filter(None, (arabic(name, country) for name in known)), '')


largest = collections.Counter()
for row in rows('cities500.txt'):
    largest[row[8], row[1]] = max(largest[row[8], row[1]], int(row[14]))
assert own.keys() <= largest.keys(), own.keys() - largest.keys()

cities = []
for file, wanted in (('cities500.txt', lambda c: c in ARAB), ('cities5000.txt', lambda c: c not in ARAB)):
    for row in rows(file):
        if row[0] == JERUSALEM:
            row[8], row[10] = 'PS', ''
        if wanted(row[8]) and row[7] not in PARTS_OF_CITIES:
            key = (row[8], row[1])
            # The largest of that name, which is not always the first in the file.
            name = own.get(key) if int(row[14]) == largest[key] else None
            cities.append((int(row[14]), row[8], name or name_of(row[0], row[8]), row[1].replace('|', ' '),
                           round(float(row[4]) * 100), round(float(row[5]) * 100), regions.get(row[8] + '.' + row[10], '')))
cities.sort(key=lambda city: -city[0])
same = collections.Counter((city[1], city[2] or city[3]) for city in cities)

out = []
for size, larger in zip(SIZES, [float('inf')] + SIZES):
    groups = collections.OrderedDict()
    for city in cities:
        if size <= city[0] < larger:
            groups.setdefault(city[1], []).append(city)
    for country, members in groups.items():
        out.append('=' + country)
        for _, _, name, latin, north, east, region in members:
            line = f'{name}|{latin}|{north}|{east}'
            out.append(line + '|' + region if region and same[country, name or latin] > 1 else line)
path = os.path.join(here, '..', 'app', 'src', 'main', 'assets', 'cities.txt')
os.makedirs(os.path.dirname(path), exist_ok=True)
open(path, 'w', encoding='utf-8', newline='\n').write('\n'.join(out))
print(len(cities), 'cities,', sum(1 for city in cities if city[2]), 'with an Arabic name,', len({city[1] for city in cities}), 'countries')
