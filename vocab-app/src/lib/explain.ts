/**
 * 쓰기 모드에서 오답을 냈을 때 "왜 틀렸는지"를 단어장 데이터로 분석한다.
 *
 * 결과는 세 부분:
 *  - reason : 왜 틀렸는지 (오타 / 다른 단어와 혼동 / 반대말 / 일부만 적음 / 영어로 적음 …)
 *  - mismatch: 입력한 뜻이 이 단어와 왜 안 어울리는지
 *  - better : 입력한 뜻이 더 어울리는 단어들 (모든 단어장에서 검색)
 */
import { BOOK_LIST, getBook, getBookMeta } from './books';
import { answerCandidatePairs, answerCandidates, normalize, stem } from './grading';
import type { Word } from './types';

export type BetterMatch = {
  word: Word;
  bookTitle: string;
  /** 어떤 근거로 찾았는지 */
  how: 'exact' | 'stem' | 'partial';
  /** 문제 단어와 철자가 비슷한 단어인지 */
  lookalike: boolean;
  sameDay: boolean;
  sameBook: boolean;
};

export type Explanation = {
  kind: 'english' | 'same-word' | 'typo' | 'negation' | 'lookalike' | 'confused' | 'partial' | 'extra' | 'unknown';
  reason: { title: string; detail: string };
  mismatch: string;
  better: BetterMatch[];
  betterNote: string;
};

// ───────────────────────── 한글 유틸 ─────────────────────────

const CHO = 'ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ';
const JUNG = 'ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ';
const JONG = [
  '',
  'ㄱ',
  'ㄲ',
  'ㄳ',
  'ㄴ',
  'ㄵ',
  'ㄶ',
  'ㄷ',
  'ㄹ',
  'ㄺ',
  'ㄻ',
  'ㄼ',
  'ㄽ',
  'ㄾ',
  'ㄿ',
  'ㅀ',
  'ㅁ',
  'ㅂ',
  'ㅄ',
  'ㅅ',
  'ㅆ',
  'ㅇ',
  'ㅈ',
  'ㅊ',
  'ㅋ',
  'ㅌ',
  'ㅍ',
  'ㅎ',
];

/** 한글 음절을 자모로 분해 ("한" → "ㅎㅏㄴ") */
export function toJamo(s: string): string {
  let out = '';
  for (const ch of s) {
    const code = ch.charCodeAt(0) - 0xac00;
    if (code >= 0 && code < 11172) {
      out += CHO[Math.floor(code / 588)] + JUNG[Math.floor((code % 588) / 28)] + JONG[code % 28];
    } else out += ch;
  }
  return out;
}

function hasBatchim(s: string): boolean {
  const t = s.replace(/['"’”)\]\s]+$/, '');
  const ch = t[t.length - 1];
  if (!ch) return false;
  const code = ch.charCodeAt(0) - 0xac00;
  if (code >= 0 && code < 11172) return code % 28 !== 0;
  // 영어 단어: 한국어로 읽었을 때 받침으로 끝나는 경우(-l, -m, -n, -ng, -ck)만 받침 취급
  if (/[a-z]/i.test(ch)) return /(l|m|n|ng|ck)$/i.test(t);
  if (/[0-9]/.test(ch)) return /[01368]$/.test(t);
  return false;
}

/** 조사 붙이기: josa('사과', '은/는') → '사과는' */
export function josa(word: string, pair: '은/는' | '이/가' | '을/를' | '과/와' | '으로/로'): string {
  const [a, b] = pair.split('/');
  return word + (hasBatchim(word) ? a : b);
}

export function levenshtein(a: string, b: string): number {
  if (a === b) return 0;
  if (!a.length) return b.length;
  if (!b.length) return a.length;
  let prev = Array.from({ length: b.length + 1 }, (_, i) => i);
  for (let i = 1; i <= a.length; i++) {
    const cur = [i];
    for (let j = 1; j <= b.length; j++) {
      cur[j] = Math.min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1));
    }
    prev = cur;
  }
  return prev[b.length];
}

/** 자모 단위 편집거리로 "오타" 여부 판단 */
function isTypo(user: string, cand: string): boolean {
  if (user === cand) return false;
  const ju = toJamo(user);
  const jc = toJamo(cand);
  const len = Math.max(ju.length, jc.length);
  const allow = len <= 6 ? 1 : len <= 12 ? 2 : 3;
  const d = levenshtein(ju, jc);
  return d > 0 && d <= allow && d / len <= 0.34;
}

/** 영어 철자가 비슷한 단어인지 (adapt/adopt, affect/effect …) */
function isLookalike(a: string, b: string): boolean {
  const x = a.toLowerCase();
  const y = b.toLowerCase();
  if (x === y) return false;
  const n = Math.min(x.length, y.length);
  if (n < 3) return false;
  const d = levenshtein(x, y);
  return d <= (n >= 6 ? 2 : 1);
}

const NEG_PREFIXES = ['불', '부', '비', '무', '미', '안', '못', '반'];

function isNegation(user: string, cand: string): boolean {
  const u = stem(user);
  const c = stem(cand);
  if (u.length < 2 || c.length < 2) return false;
  for (const p of NEG_PREFIXES) {
    if (u === p + c || c === p + u) return true;
  }
  return false;
}

// ───────────────────────── 뜻 → 단어 역색인 ─────────────────────────

type Entry = { word: Word; bookId: string; cands: string[] };
let exactIndex: Map<string, Entry[]> | null = null;
let stemIndex: Map<string, Entry[]> | null = null;
let allEntries: Entry[] = [];

function ensureIndex() {
  if (exactIndex && stemIndex) return;
  exactIndex = new Map();
  stemIndex = new Map();
  allEntries = [];
  for (const meta of BOOK_LIST) {
    const book = getBook(meta.id);
    if (!book) continue;
    for (const word of book.words) {
      const entry: Entry = { word, bookId: meta.id, cands: answerCandidates(word.full ?? word.meaning) };
      allEntries.push(entry);
      const seen = new Set<string>();
      for (const c of entry.cands) {
        if (!seen.has(c)) {
          seen.add(c);
          push(exactIndex, c, entry);
        }
        const s = stem(c);
        if (s !== c && !seen.has('~' + s)) {
          seen.add('~' + s);
          push(stemIndex, s, entry);
        }
      }
    }
  }
}

function push(map: Map<string, Entry[]>, key: string, e: Entry) {
  const arr = map.get(key);
  if (arr) arr.push(e);
  else map.set(key, [e]);
}

function bookOf(id: string) {
  return id.replace(/-\d+$/, '');
}

/** 입력한 뜻이 어울리는 단어 찾기 */
function findBetter(user: string, target: Word, max = 4): BetterMatch[] {
  ensureIndex();
  const targetBook = bookOf(target.id);
  const targetWord = target.word.toLowerCase();
  const out = new Map<string, BetterMatch>(); // key: 영단어 (단어장 중복 제거)

  const add = (e: Entry, how: BetterMatch['how']) => {
    const key = e.word.word.toLowerCase();
    if (key === targetWord) return;
    const sameBook = e.bookId === targetBook;
    const sameDay = sameBook && e.word.day === target.day;
    const prev = out.get(key);
    // 같은 영단어가 여러 단어장에 있으면 문제 단어와 같은 단어장 것을 우선
    if (prev && (prev.how === how ? !sameBook || prev.sameBook : rank(prev.how) <= rank(how))) return;
    out.set(key, {
      word: e.word,
      bookTitle: getBookMeta(e.bookId)?.title ?? '',
      how,
      lookalike: isLookalike(e.word.word, target.word),
      sameDay,
      sameBook,
    });
  };

  const us = stem(user);
  for (const e of exactIndex!.get(user) ?? []) add(e, 'exact');
  if (us.length >= 2) {
    for (const e of stemIndex!.get(us) ?? []) add(e, 'stem');
    for (const e of exactIndex!.get(us) ?? []) add(e, 'stem');
  }
  // 부분 일치: 입력이 뜻 항목에 포함되거나(2글자 이상) 뜻 항목이 입력에 포함
  if (out.size < max && user.length >= 3) {
    for (const e of allEntries) {
      if (out.size >= max * 3) break;
      if (e.cands.some((c) => (c.length >= 2 && user.includes(c)) || (user.length >= 2 && c.includes(user)))) {
        add(e, 'partial');
      }
    }
  }

  return [...out.values()]
    .sort((a, b) => {
      const r = rank(a.how) - rank(b.how);
      if (r) return r;
      const l = Number(b.lookalike) - Number(a.lookalike);
      if (l) return l;
      const d = Number(b.sameDay) - Number(a.sameDay);
      if (d) return d;
      return Number(b.sameBook) - Number(a.sameBook);
    })
    .slice(0, max);
}

function rank(how: BetterMatch['how']) {
  return how === 'exact' ? 0 : how === 'stem' ? 1 : 2;
}

/** 문제 단어와 철자가 비슷한 단어들 (헷갈리기 쉬운 단어 안내용) */
export function lookalikesOf(target: Word, max = 3): BetterMatch[] {
  ensureIndex();
  const targetBook = bookOf(target.id);
  const seen = new Set<string>([target.word.toLowerCase()]);
  const out: BetterMatch[] = [];
  for (const e of allEntries) {
    const key = e.word.word.toLowerCase();
    if (seen.has(key) || !isLookalike(e.word.word, target.word)) continue;
    seen.add(key);
    const sameBook = e.bookId === targetBook;
    out.push({
      word: e.word,
      bookTitle: getBookMeta(e.bookId)?.title ?? '',
      how: 'partial',
      lookalike: true,
      sameDay: sameBook && e.word.day === target.day,
      sameBook,
    });
  }
  return out.sort((a, b) => Number(b.sameBook) - Number(a.sameBook)).slice(0, max);
}

// ───────────────────────── 설명 생성 ─────────────────────────

function where(m: BetterMatch, target: Word): string {
  if (m.sameDay) return '같은 Day';
  if (m.sameBook) return `Day ${m.word.day}`;
  return `${m.bookTitle} Day ${m.word.day}`;
}

function meaningOf(w: Word) {
  return w.full ?? w.meaning;
}

export function explainWrongAnswer(rawInput: string, target: Word): Explanation {
  const input = rawInput.trim();
  const word = target.word;
  const meaning = meaningOf(target);
  const pairs = answerCandidatePairs(meaning);
  const cands = pairs.map((c) => c.norm);
  /** 정규화된 후보 → 화면용 원문 */
  const show = (norm: string) => pairs.find((c) => c.norm === norm)?.text ?? norm;
  const primary = show(cands[0] ?? meaning);

  const baseMismatch = `${josa(word, '은/는')} '${meaning}'${hasBatchim(meaning) ? '이' : ''}라는 뜻이에요. '${input}'${hasBatchim(input) ? '은' : '는'} 이 뜻 어디에도 들어 있지 않아요.`;

  // 1) 영어로 적은 경우
  if (/^[a-zA-Z\s'-]+$/.test(input)) {
    const same = input.toLowerCase().replace(/\s+/g, '') === word.toLowerCase().replace(/\s+/g, '');
    return {
      kind: same ? 'same-word' : 'english',
      reason: same
        ? { title: '영단어를 그대로 적었어요', detail: `뜻을 물어보는 문제예요. ${word}의 한국어 뜻을 적어야 해요.` }
        : {
            title: '영어로 적었어요',
            detail: `한국어 뜻을 적어야 해요. '${input}'${hasBatchim(input) ? '은' : '는'} 영어 단어라서 채점할 수 없어요.`,
          },
      mismatch: `${josa(word, '은/는')} '${meaning}'${hasBatchim(meaning) ? '이' : ''}라는 뜻이에요.`,
      better: [],
      betterNote: '',
    };
  }

  // 입력을 쉼표 등으로 나눠 가장 그럴듯한 부분으로 분석
  const parts = input
    .split(/[,;/、]/)
    .map((p) => normalize(p))
    .filter(Boolean);
  const user = parts[0] ?? normalize(input);
  const shown = input.split(/[,;/、]/)[0].trim() || input;

  // 2) 반대말
  for (const c of cands) {
    if (isNegation(user, c)) {
      return {
        kind: 'negation',
        reason: {
          title: '반대 뜻을 적었어요',
          detail: `'${shown}'${hasBatchim(shown) ? '은' : '는'} '${show(c)}'의 반대말이에요.`,
        },
        mismatch: `${josa(word, '은/는')} '${show(c)}' 쪽 뜻이라 정반대 의미가 돼요.`,
        better: findBetter(user, target),
        betterNote: '',
      };
    }
  }

  // 3) 정답 뒤에 다른 말이 붙음 ("충고하다고")
  for (const c of cands) {
    if (c.length >= 2 && user.includes(c) && c !== user) {
      const rest = user.replace(c, '').trim();
      return {
        kind: 'extra',
        reason: {
          title: '뜻에 없는 말이 붙었어요',
          detail: `'${show(c)}'까지는 맞지만 '${rest}'${hasBatchim(rest) ? '이' : '가'} 더 붙어서 다른 표현이 됐어요.`,
        },
        mismatch: `${josa(word, '은/는')} '${show(c)}'예요. 덧붙인 말 없이 '${show(c)}'${hasBatchim(c) ? '으로' : '로'} 적어 주세요.`,
        better: findBetter(user, target).filter((m) => m.how !== 'partial'),
        betterNote: '',
      };
    }
  }

  // 4) 오타
  for (const c of cands) {
    if (isTypo(user, c) || (stem(user).length >= 2 && isTypo(stem(user), stem(c)))) {
      const better = findBetter(user, target).filter((m) => m.how === 'exact');
      return {
        kind: 'typo',
        reason: {
          title: '철자가 조금 달라요',
          detail: `'${shown}' → 정답은 '${show(c)}'예요. ${better.length ? '그런데 적은 대로라면 다른 단어의 뜻이 돼요.' : '글자를 다시 확인해 보세요.'}`,
        },
        mismatch: better.length
          ? `'${shown}'${hasBatchim(shown) ? '은' : '는'} 글자 하나 차이로 전혀 다른 뜻이 돼요. ${josa(word, '은/는')} '${show(c)}'예요.`
          : `${josa(word, '은/는')} '${meaning}'${hasBatchim(meaning) ? '이' : ''}라는 뜻이에요. 의미는 거의 맞았으니 철자만 고치면 돼요.`,
        better,
        betterNote: '',
      };
    }
  }

  const all = findBetter(user, target);
  const exact = all.filter((m) => m.how !== 'partial');
  const better = exact.length ? exact : all;
  const look = exact.find((m) => m.lookalike);

  // 5) 철자가 비슷한 다른 단어와 혼동
  if (look) {
    return {
      kind: 'lookalike',
      reason: {
        title: '비슷한 단어와 헷갈렸어요',
        detail: `'${shown}'${hasBatchim(shown) ? '은' : '는'} ${look.word.word}의 뜻이에요. ${word}${hasBatchim(word) ? '과' : '와'} 철자가 비슷해서 자주 헷갈리는 단어예요.`,
      },
      mismatch: `${word} = '${meaning}', ${look.word.word} = '${meaningOf(look.word)}'. 생김새는 닮았지만 뜻은 전혀 달라요.`,
      better,
      betterNote: '',
    };
  }

  // 6) 다른 단어의 뜻
  if (exact.length) {
    const m = exact[0];
    return {
      kind: 'confused',
      reason: {
        title: '다른 단어의 뜻을 적었어요',
        detail: `'${shown}'${hasBatchim(shown) ? '은' : '는'} ${m.word.word}(${where(m, target)})의 뜻이에요.`,
      },
      mismatch: baseMismatch,
      better,
      betterNote: '',
    };
  }

  // 7) 뜻의 일부만 적음
  for (const c of cands) {
    if (user.length >= 2 && c.includes(user) && c !== user) {
      return {
        kind: 'partial',
        reason: {
          title: '뜻의 일부만 적었어요',
          detail: `'${shown}'${hasBatchim(shown) ? '은' : '는'} '${show(c)}'의 일부예요. 핵심 의미가 드러나게 '${show(c)}'${hasBatchim(c) ? '으로' : '로'} 적어 주세요.`,
        },
        mismatch: `'${shown}'만으로는 ${word}의 뜻이 정확히 전달되지 않아요. 전체 뜻은 '${meaning}'${hasBatchim(meaning) ? '이' : ''}에요.`,
        better,
        betterNote: better.length
          ? `'${shown}'${hasBatchim(shown) ? '은' : '는'} 오히려 아래 단어의 뜻에 가까워요.`
          : '',
      };
    }
  }

  // 8) 모르겠음 → 부분 일치 단어 + 헷갈리기 쉬운 단어 안내
  const tips = lookalikesOf(target);
  return {
    kind: 'unknown',
    reason: {
      title: '이 단어의 뜻이 아니에요',
      detail:
        better.length > 0
          ? `'${shown}'${hasBatchim(shown) ? '은' : '는'} ${word}의 뜻과 관련이 없어요. 비슷한 뜻을 가진 단어는 아래에서 확인해 보세요.`
          : `'${shown}'${hasBatchim(shown) ? '은' : '는'} 단어장 어디에도 없는 뜻이에요. ${word}의 뜻 '${primary}'${hasBatchim(primary) ? '을' : '를'} 다시 외워 두세요.`,
    },
    mismatch: baseMismatch,
    better: better.length ? better : tips,
    betterNote: better.length
      ? ''
      : tips.length
        ? `${word}${hasBatchim(word) ? '과' : '와'} 철자가 비슷해서 헷갈리기 쉬운 단어예요.`
        : '',
  };
}
