/**
 * 주관식(직접 입력) 채점.
 *
 * 뜻 문자열 예: "개발하다, 발달[발전]하다", "입증하다, 증명하다; (행동으로) 보여 주다"
 *  - 쉼표/세미콜론/슬래시로 나눈 각 항목이 하나의 정답 후보
 *  - 대괄호 [A]는 바로 앞 글자군과 교체 가능한 표기 → 두 가지 모두 후보로
 *  - 소괄호 (…)는 보조 설명이므로 제거
 *  - 공백·기호 제거 후 비교하고, '하다/되다/한/의' 같은 어미 차이는 허용
 */

export function normalize(s: string): string {
  return s
    .toLowerCase()
    .replace(/\([^)]*\)/g, '')
    .replace(/[~…·\-–—.!?'"`]/g, '')
    .replace(/\s+/g, '')
    .trim();
}

function expandBrackets(s: string): string[] {
  // "발달[발전]하다" → ["발달하다", "발전하다"]
  const m = s.match(/^(.*?)(\S+?)\[([^\]]+)\](.*)$/);
  if (!m) return [s];
  const [, pre, base, alt, post] = m;
  const alts = alt.split('/').map((a) => a.trim());
  const results = [`${pre}${base}${post}`, ...alts.map((a) => `${pre}${a}${post}`)];
  return results.flatMap(expandBrackets);
}

export function answerCandidates(meaning: string): string[] {
  const parts = meaning
    .replace(/\([^)]*\)/g, ' ')
    .split(/[,;/、]/)
    .map((p) => p.trim())
    .filter(Boolean);
  const out = new Set<string>();
  for (const p of parts) {
    for (const e of expandBrackets(p)) {
      const n = normalize(e);
      if (n) out.add(n);
    }
  }
  if (out.size === 0) out.add(normalize(meaning));
  return [...out];
}

const SUFFIXES = [
  '스러운',
  '스럽다',
  '적인',
  '하다',
  '되다',
  '시키다',
  '롭다',
  '로운',
  '한',
  '의',
  '인',
  '된',
  '히',
  '게',
];

function stem(s: string): string {
  for (const suf of SUFFIXES) {
    if (s.length > suf.length + 1 && s.endsWith(suf)) return s.slice(0, -suf.length);
  }
  return s;
}

export function isCorrectAnswer(input: string, meaning: string): boolean {
  const user = normalize(input);
  if (!user) return false;
  const cands = answerCandidates(meaning);
  if (cands.includes(user)) return true;
  const userStem = stem(user);
  for (const c of cands) {
    if (userStem.length >= 2 && stem(c) === userStem) return true;
    // 긴 뜻("~의 원인이 되다")의 핵심부만 적은 경우: 후보가 입력을 포함하고 길이 차이가 작을 때
    if (user.length >= 3 && c.includes(user) && user.length >= c.length - 2) return true;
  }
  return false;
}
