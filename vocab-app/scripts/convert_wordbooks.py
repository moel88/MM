# 원본 엑셀/PDF 단어장 → src/data/books/*.json 변환
# 사용법: python3 scripts/convert_wordbooks.py <원본 폴더> src/data/books
import json, re, sys, os
import openpyxl, pdfplumber

UP = sys.argv[1].rstrip('/') + '/'

# 원본 파일명 (원본 폴더 안의 파일명에 맞게 수정)
FILES = {
    'ms-basic': 'Word Master 중등 BASIC (2022).xlsx',       # 시트: _원본, _뜻축소
    'ms-adv': 'Word Master 중등 실력 (2022).xlsx',          # 시트: _원본, _뜻축소
    'ms-hard': 'Word Master 중등 고난도 (2022).xlsx',       # 시트: _원본, _뜻축소 (Day NN(+Plus) 포함)
    'hs-basic': 'Word Master 고등 Basic.xlsx',              # 2행 헤더(Day, 번호, English, 의미), Day 빈칸은 위 값 유지
    'hs-complete': 'Word Master 고등 Complete (2025).xlsx', # 헤더(범위, 영단어, 한글뜻)
    'essential-2000': '필수 영단어 2000.pdf',               # 페이지당 DAY 2개, 각 40단어 표
}
OUT = sys.argv[2]
os.makedirs(OUT, exist_ok=True)

def clean(s):
    if s is None: return ''
    s = str(s).replace('\n', ' ')
    s = re.sub(r'\s+', ' ', s).strip()
    s = re.sub(r'\s*([,;])\s*', r'\1 ', s).strip()
    return s

def day_num(label):
    m = re.search(r'(\d+)', str(label))
    return int(m.group(1)) if m else 0

def write_book(book_id, title, level, words, source):
    seen = set(); out = []
    for w in words:
        w['word'] = clean(w['word']); w['meaning'] = clean(w['meaning'])
        if 'full' in w:
            w['full'] = clean(w['full'])
            if w['full'] == w['meaning']: del w['full']
        if not w['word'] or not w['meaning']: continue
        key = (w['day'], w.get('plus', False), w['word'].lower())
        if key in seen: continue
        seen.add(key); out.append(w)
    for i, w in enumerate(out):
        w['id'] = f'{book_id}-{i}'
    days = sorted({w['day'] for w in out})
    data = {'id': book_id, 'title': title, 'level': level, 'source': source,
            'dayCount': len(days), 'wordCount': len(out), 'words': out}
    with open(os.path.join(OUT, f'{book_id}.json'), 'w', encoding='utf-8') as f:
        json.dump(data, f, ensure_ascii=False, separators=(',', ':'))
    print(book_id, title, len(out), 'words,', len(days), 'days')
    return {'id': book_id, 'title': title, 'level': level, 'dayCount': len(days), 'wordCount': len(out)}

def xlsx_two_sheets(fname, book_id, title, level):
    wb = openpyxl.load_workbook(UP + fname, read_only=True)
    orig, short = wb.worksheets[0], wb.worksheets[1]
    rows_o = list(orig.iter_rows(values_only=True))[1:]
    rows_s = list(short.iter_rows(values_only=True))[1:]
    short_map = {}
    for r in rows_s:
        if r and r[1]: short_map[(clean(r[0]), clean(r[1]))] = clean(r[2])
    words = []
    for r in rows_o:
        if not r or not r[1]: continue
        d, w, m = clean(r[0]), clean(r[1]), clean(r[2])
        s = short_map.get((d, w), m)
        entry = {'day': day_num(d), 'word': w, 'meaning': s or m, 'full': m}
        if 'plus' in d.lower(): entry['plus'] = True
        words.append(entry)
    return write_book(book_id, title, level, words, 'Word Master')

books = []
# 1. 중등 BASIC
books.append(xlsx_two_sheets(FILES['ms-basic'],
                             'ms-basic', '중등 BASIC', '중등'))
# 2. 중등 실력
books.append(xlsx_two_sheets(FILES['ms-adv'],
                             'ms-adv', '중등 실력', '중등'))
# 3. 중등 고난도
books.append(xlsx_two_sheets(FILES['ms-hard'],
                             'ms-hard', '중등 고난도', '중등'))

# 4. 고등 Basic (Day column forward-filled; header on row 2)
wb = openpyxl.load_workbook(UP + FILES['hs-basic'], read_only=True)
ws = wb.worksheets[0]
words = []; cur = 0
for i, r in enumerate(ws.iter_rows(values_only=True)):
    if i < 2 or not r: continue
    if r[0]: cur = day_num(r[0])
    if r[2] and r[3]:
        words.append({'day': cur, 'word': r[2], 'meaning': r[3]})
books.append(write_book('hs-basic', '고등 Basic', '고등', words, 'Word Master'))

# 5. 고등 Complete 2025
wb = openpyxl.load_workbook(UP + FILES['hs-complete'], read_only=True)
ws = wb.worksheets[0]
words = []
for i, r in enumerate(ws.iter_rows(values_only=True)):
    if i < 1 or not r or not r[1]: continue
    words.append({'day': day_num(r[0]), 'word': r[1], 'meaning': r[2]})
books.append(write_book('hs-complete', '고등 Complete', '고등', words, 'Word Master'))

# 6. 2000 PDF (two DAY columns per page)
pdf = pdfplumber.open(UP + FILES['essential-2000'])
words = []
for pi, p in enumerate(pdf.pages):
    for t in p.extract_tables():
        d1, d2 = 2 * pi + 1, 2 * pi + 2  # page 23 header reads "DAY 345" in the PDF; derive from page index
        for row in t[1:]:
            if len(row) < 6: continue
            if row[1] and row[2]: words.append({'day': d1, 'word': row[1], 'meaning': row[2]})
            if row[4] and row[5]: words.append({'day': d2, 'word': row[4], 'meaning': row[5]})
books.append(write_book('essential-2000', '필수 영단어 2000', '수능', words, 'PDF'))

with open(os.path.join(OUT, 'index.json'), 'w', encoding='utf-8') as f:
    json.dump(books, f, ensure_ascii=False, indent=2)
print(json.dumps(books, ensure_ascii=False))
