#!/usr/bin/env python3
"""Build a public organization directory from OpenStreetMap extracts, not call logs.
Data: © OpenStreetMap contributors, ODbL 1.0, https://www.openstreetmap.org/copyright.
Requires pyosmium only for .pbf imports; JSON imports and publishing are standard-library.
"""
import argparse, csv, gzip, io, json, pathlib, re, unicodedata, collections, sys

ATTRIB = "© OpenStreetMap contributors"
CATS = {
    'amenity': {
        'bank':'Банк', 'hospital':'Больница','clinic':'Клиника','pharmacy':'Аптека',
        'school':'Школа','kindergarten':'Детский сад','university':'Вуз','college':'Колледж',
        'post_office':'Почта','library':'Библиотека','courthouse':'Суд','townhall':'Госслужбы',
        'police':'Госслужбы','fire_station':'Госслужбы','dentist':'Стоматология',
    },
    'healthcare': {'hospital':'Больница','clinic':'Клиника','dentist':'Стоматология','laboratory':'Лаборатория'},
    'office': {'government':'Госслужбы','insurance':'Страхование','company':'Организация','financial':'Финансы','telecommunication':'Связь'},
    'shop': {'supermarket':'Магазин','department_store':'Магазин','electronics':'Электроника','chemist':'Магазин','mobile_phone':'Связь','mall':'Торговый центр','medical_supply':'Медтовары'},
}
PRIORITY={'Банк':0,'Финансы':0,'Страхование':0,'Связь':0,'Госслужбы':0,'Больница':1,'Клиника':1,'Аптека':1,'Стоматология':1,'Лаборатория':1,'Почта':1}
MAX_BYTES=2*1024*1024
MAX_ENTRIES=20000

def safe_text(value,limit):
    if not isinstance(value,str):return ''
    v=' '.join(value.split())
    if not v or len(v)>limit or any(unicodedata.category(c) in ('Cc','Cf') for c in v): return ''
    return v

def phone_keys(value):
    """Only explicit full Russian fixed-line or toll-free numbers, never mobiles or guessed area codes."""
    for part in re.split(r'[;,/\n]',value or ''):
        part=part.strip()
        if not re.fullmatch(r'\+?[0-9() .-]+',part):continue
        n=re.sub(r'[^0-9]','',part)
        if n.startswith('007') and len(n)==13:n=n[2:]
        elif n.startswith('8') and len(n)==11 and not part.startswith('+'):n='7'+n[1:]
        if re.fullmatch(r'7[348][0-9]{9}',n):yield n

def name_key(name):
    return re.sub(r'[^\w]+','',name.casefold().replace('ё','е'))

def record(tags,typ,id):
    if typ not in ('node','way','relation') or not isinstance(id,int) or id<=0:return
    cat=next((CATS[k][tags[k]] for k in CATS if tags.get(k) in CATS[k]),None)
    if not cat:return
    # Prefer the chain brand for branches sharing one corporate contact.
    brand=safe_text(tags.get('brand:ru') or tags.get('brand'),100)
    name=brand or safe_text(tags.get('name:ru') or tags.get('name'),100)
    if not name:return
    if tags.get('office')=='company' and not brand and not re.search(r'\b(ООО|АО|ПАО|ЗАО|ОАО|ГУП|МУП|ФГУП)\b',name,re.I):return
    if tags.get('access')=='private' or tags.get('disused')=='yes' or tags.get('abandoned')=='yes':return
    source=f'https://www.openstreetmap.org/{typ}/{id}'
    for n in set(phone_keys(tags.get('phone')))|set(phone_keys(tags.get('contact:phone'))):
        yield (n,name,cat+' · '+ATTRIB,source)

def from_json(path):
    data=json.loads(path.read_text(encoding='utf-8'))
    if 'remark' in data or not isinstance(data.get('elements'),list):raise ValueError('incomplete/invalid Overpass response')
    for el in data['elements']:
        yield from record(el.get('tags',{}),el.get('type'),el.get('id'))

def from_pbf(path):
    import osmium
    class Handler(osmium.SimpleHandler):
        def __init__(self):super().__init__();self.rows=[]
        def collect(self,o,typ):
            if 'phone' in o.tags or 'contact:phone' in o.tags:self.rows.extend(record(dict(o.tags),typ,o.id))
        def node(self,o):self.collect(o,'node')
        def way(self,o):self.collect(o,'way')
        def relation(self,o):self.collect(o,'relation')
    h=Handler();h.apply_file(str(path),locations=False);yield from h.rows

def load_rows(path,header=False):
    with (gzip.open(path,'rt',encoding='utf-8',newline='') if path.suffix=='.gz' else path.open(encoding='utf-8',newline='')) as f:
        if header:
            line=f.readline().rstrip('\r\n')
            if not re.fullmatch(r'AZDIR\t[1-9][0-9]{0,8}',line):raise ValueError('bad header')
        return [tuple(row) for row in csv.reader(f,delimiter='\t',quoting=csv.QUOTE_NONE) if row]

def write_snapshot(dest,rows):
    # Keep conflicts in source snapshot; merge stage filters them across all regions.
    rows=sorted(set(rows))
    if not rows:raise ValueError('Refusing to overwrite snapshot with empty data')
    if dest.exists():
        old=len(load_rows(dest))
        if len(rows)<old*.7:raise ValueError('Refusing suspicious >30% drop in source data')
    dest.parent.mkdir(parents=True,exist_ok=True)
    tmp=dest.with_suffix('.tmp')
    data=''.join('\t'.join(row)+'\n' for row in rows).encode('utf-8')
    tmp.write_bytes(gzip.compress(data,compresslevel=9,mtime=0))
    tmp.replace(dest)
    return len(rows)

def merge(official,snapshots):
    manual=load_rows(official,True)
    clean={r[0]:r for r in manual}
    if len(clean)!=len(manual):raise ValueError('duplicate official numbers')
    groups=collections.defaultdict(list)
    for p in sorted(snapshots.glob('*.tsv.gz')):
        for row in load_rows(p):
            if len(row)!=4 or not re.fullmatch(r'7[348][0-9]{9}',row[0]) or ATTRIB not in row[2] or not re.fullmatch(r'https://www\.openstreetmap\.org/(node|way|relation)/[1-9][0-9]*',row[3]):
                raise ValueError(f'Bad snapshot record: {p}')
            groups[row[0]].append(row)
    candidates=[];conflicts=0
    for phone,rows in groups.items():
        if phone in clean:continue
        if len({name_key(r[1]) for r in rows})!=1:conflicts+=1;continue
        row=min(rows,key=lambda r:(PRIORITY.get(r[2].split(' · ')[0],2),len(r[1]),r))
        candidates.append(row)
    candidates.sort(key=lambda r:(PRIORITY.get(r[2].split(' · ')[0],2),r[0]))
    byte_count=40+sum(len(('\t'.join(r)+'\n').encode()) for r in clean.values())
    for row in candidates:
        size=len(('\t'.join(row)+'\n').encode())
        if len(clean)>=MAX_ENTRIES or byte_count+size>MAX_BYTES:continue
        clean[row[0]]=row;byte_count+=size
    print(json.dumps({'official':len(manual),'distinct_osm_candidates':len(groups),'ambiguous_excluded':conflicts,'included':len(clean),'bytes':byte_count},ensure_ascii=False))
    return sorted(clean.values())

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('--root',type=pathlib.Path,default=pathlib.Path(__file__).parent)
    sub=parser.add_subparsers(dest='command',required=True)
    p=sub.add_parser('import');p.add_argument('region');p.add_argument('file',type=pathlib.Path)
    p=sub.add_parser('build');p.add_argument('output',type=pathlib.Path)
    a=parser.parse_args();root=a.root
    if a.command=='import':
        if not re.fullmatch(r'[a-z0-9-]+',a.region):raise ValueError('invalid region')
        rows=from_json(a.file) if a.file.suffix=='.json' else from_pbf(a.file)
        count=write_snapshot(root/'snapshots'/(a.region+'.tsv.gz'),rows)
        print(f'{a.region}: {count} source associations')
    else:
        rows=merge(root/'official.tsv',root/'snapshots')
        body=''.join('\t'.join(row)+'\n' for row in rows)
        old=a.output.read_text(encoding='utf-8') if a.output.exists() else ''
        if old.partition('\n')[2]==body:
            print('No directory change');return
        rev=int(old.partition('\n')[0].split('\t')[1])+1 if old else 1
        content=f'AZDIR\t{rev}\n'+body
        if len(content.encode())>MAX_BYTES or len(rows)>MAX_ENTRIES:raise ValueError('limits exceeded')
        a.output.parent.mkdir(parents=True,exist_ok=True)
        tmp=a.output.with_suffix('.tmp');tmp.write_text(content,encoding='utf-8');tmp.replace(a.output)
        print(f'Published candidate revision {rev}, {len(rows)} entries ({len(content.encode())} bytes)')

if __name__=='__main__':main()
