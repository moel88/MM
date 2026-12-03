export type Word = {
  id: string;
  day: number;
  word: string;
  meaning: string;
  /** 원본(축소 전) 뜻. meaning과 같으면 생략 */
  full?: string;
  /** Word Master +Plus 섹션 단어 */
  plus?: boolean;
};

export type Book = {
  id: string;
  title: string;
  level: string;
  source: string;
  dayCount: number;
  wordCount: number;
  words: Word[];
};

export type BookMeta = Pick<Book, 'id' | 'title' | 'level' | 'dayCount' | 'wordCount'>;

/**
 * 학습 모드
 * - see-choice : 영단어 보고 뜻 4지선다
 * - see-type   : 영단어 보고 뜻 직접 입력
 * - hear-choice: 발음만 듣고 뜻 4지선다
 * - hear-type  : 발음만 듣고 뜻 직접 입력
 */
export type Mode = 'see-choice' | 'see-type' | 'hear-choice' | 'hear-type';

export const MODES: { id: Mode; title: string; desc: string; icon: string }[] = [
  { id: 'see-choice', title: '보고 고르기', desc: '영단어를 보고 뜻을 4개 중에 선택', icon: '👀' },
  { id: 'see-type', title: '보고 쓰기', desc: '영단어를 보고 뜻을 직접 입력', icon: '✍️' },
  { id: 'hear-choice', title: '듣고 고르기', desc: '발음만 듣고 뜻을 4개 중에 선택', icon: '🎧' },
  { id: 'hear-type', title: '듣고 쓰기', desc: '발음만 듣고 뜻을 직접 입력', icon: '🎧✍️' },
];

export const modeTitle = (m: Mode) => MODES.find((x) => x.id === m)?.title ?? m;
export const isHearMode = (m: Mode) => m.startsWith('hear');
export const isTypeMode = (m: Mode) => m.endsWith('type');

export type WordStat = {
  /** 맞힌 횟수 */
  c: number;
  /** 틀린 횟수 */
  w: number;
  /** 연속 정답 횟수 (틀리면 0) */
  streak: number;
  /** 마지막 학습 시각 (ms) */
  last: number;
  lastOk: boolean;
};

export type SessionRecord = {
  at: number;
  bookId: string;
  days: number[];
  mode: Mode;
  total: number;
  correct: number;
};

export type Progress = {
  words: Record<string, WordStat>;
  sessions: SessionRecord[];
};

/** 오답노트에서 졸업하려면 필요한 연속 정답 수 */
export const MASTER_STREAK = 2;
