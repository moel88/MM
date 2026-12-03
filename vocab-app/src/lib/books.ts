import type { Book, BookMeta, Word } from './types';

// Metro는 require()한 JSON을 번들에 포함시키므로 오프라인에서도 동작한다.
const LOADERS: Record<string, () => Book> = {
  'ms-basic': () => require('../data/books/ms-basic.json'),
  'ms-adv': () => require('../data/books/ms-adv.json'),
  'ms-hard': () => require('../data/books/ms-hard.json'),
  'hs-basic': () => require('../data/books/hs-basic.json'),
  'hs-complete': () => require('../data/books/hs-complete.json'),
  'essential-2000': () => require('../data/books/essential-2000.json'),
};

export const BOOK_LIST: BookMeta[] = require('../data/books/index.json');

const cache = new Map<string, Book>();

export function getBook(id: string): Book | undefined {
  if (cache.has(id)) return cache.get(id);
  const loader = LOADERS[id];
  if (!loader) return undefined;
  const book = loader();
  cache.set(id, book);
  return book;
}

export function getBookMeta(id: string): BookMeta | undefined {
  return BOOK_LIST.find((b) => b.id === id);
}

const wordIndex = new Map<string, Word>();
export function findWord(id: string): Word | undefined {
  if (wordIndex.has(id)) return wordIndex.get(id);
  const bookId = id.replace(/-\d+$/, '');
  const book = getBook(bookId);
  if (!book) return undefined;
  for (const w of book.words) wordIndex.set(w.id, w);
  return wordIndex.get(id);
}

export function bookHasPlus(book: Book): boolean {
  return book.words.some((w) => w.plus);
}

export function wordsForDays(book: Book, days: number[], includePlus: boolean): Word[] {
  const set = new Set(days);
  return book.words.filter((w) => set.has(w.day) && (includePlus || !w.plus));
}

export function shuffle<T>(arr: T[]): T[] {
  const a = arr.slice();
  for (let i = a.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [a[i], a[j]] = [a[j], a[i]];
  }
  return a;
}

/**
 * 4지선다 보기 생성: 정답 + 오답 3개.
 * 오답은 같은 Day 단어 → 같은 단어장 전체 순으로 뽑고, 뜻이 겹치지 않게 한다.
 */
export function makeChoices(target: Word, pool: Word[], book: Book): string[] {
  const answer = displayMeaning(target.meaning);
  const used = new Set<string>([normalizeMeaning(target.meaning), normalizeMeaning(answer)]);
  const picked: string[] = [];
  const take = (cands: Word[]) => {
    for (const w of shuffle(cands)) {
      if (picked.length >= 3) return;
      const short = displayMeaning(w.meaning);
      const key = normalizeMeaning(w.meaning);
      const shortKey = normalizeMeaning(short);
      if (w.id === target.id || used.has(key) || used.has(shortKey)) continue;
      if (w.word.toLowerCase() === target.word.toLowerCase()) continue;
      used.add(key);
      used.add(shortKey);
      picked.push(short);
    }
  };
  take(pool.filter((w) => w.day === target.day));
  if (picked.length < 3) take(pool);
  if (picked.length < 3) take(book.words);
  return shuffle([answer, ...picked]);
}

/**
 * 보기/문제에 보여줄 짧은 뜻. 세미콜론으로 나뉜 의미 묶음을 앞에서부터 모아
 * 너무 길어지기 전까지만 보여준다. (전체 뜻은 정답 공개 시 함께 표시)
 */
export function displayMeaning(meaning: string, maxLen = 26): string {
  const groups = meaning
    .split(';')
    .map((g) => g.trim())
    .filter(Boolean);
  if (groups.length <= 1 || meaning.length <= maxLen) return meaning;
  let out = groups[0];
  for (let i = 1; i < groups.length; i++) {
    if ((out + '; ' + groups[i]).length > maxLen) break;
    out += '; ' + groups[i];
  }
  return out;
}

function normalizeMeaning(s: string) {
  return s.replace(/\s+/g, '').toLowerCase();
}
