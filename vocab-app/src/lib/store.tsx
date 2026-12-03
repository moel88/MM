import AsyncStorage from '@react-native-async-storage/async-storage';
import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { MASTER_STREAK, type Mode, type Progress, type SessionRecord, type WordStat } from './types';

const KEY = 'vocab-master/progress/v1';
const EMPTY: Progress = { words: {}, sessions: [] };

type Ctx = {
  progress: Progress;
  ready: boolean;
  /** 한 문제 결과 기록 */
  record: (wordId: string, ok: boolean) => void;
  /** 세션(한 번의 학습) 결과 기록 */
  addSession: (s: Omit<SessionRecord, 'at'>) => void;
  /** 오답노트 단어 ID 목록 (최근에 틀린 순) */
  wrongIds: string[];
  /** 특정 단어를 오답노트에서 제거(졸업 처리) */
  dismissWrong: (wordId: string) => void;
  resetAll: () => Promise<void>;
};

const StoreContext = createContext<Ctx | null>(null);

export function StoreProvider({ children }: { children: React.ReactNode }) {
  const [progress, setProgress] = useState<Progress>(EMPTY);
  const [ready, setReady] = useState(false);
  const loaded = useRef(false);

  useEffect(() => {
    AsyncStorage.getItem(KEY)
      .then((raw) => {
        if (raw) {
          const parsed = JSON.parse(raw) as Progress;
          setProgress({ words: parsed.words ?? {}, sessions: parsed.sessions ?? [] });
        }
      })
      .catch(() => {})
      .finally(() => {
        loaded.current = true;
        setReady(true);
      });
  }, []);

  // 변경 즉시 저장 (디바운스 없이) – 답을 고른 직후 앱이 종료돼도 기록이 남도록
  useEffect(() => {
    if (!loaded.current) return;
    AsyncStorage.setItem(KEY, JSON.stringify(progress)).catch(() => {});
  }, [progress]);

  const update = useCallback((fn: (p: Progress) => Progress) => {
    setProgress((prev) => fn(prev));
  }, []);

  const record = useCallback(
    (wordId: string, ok: boolean) => {
      update((p) => {
        const cur: WordStat = p.words[wordId] ?? { c: 0, w: 0, streak: 0, last: 0, lastOk: false };
        const stat: WordStat = {
          c: cur.c + (ok ? 1 : 0),
          w: cur.w + (ok ? 0 : 1),
          streak: ok ? cur.streak + 1 : 0,
          last: Date.now(),
          lastOk: ok,
        };
        return { ...p, words: { ...p.words, [wordId]: stat } };
      });
    },
    [update],
  );

  const addSession = useCallback(
    (s: Omit<SessionRecord, 'at'>) => {
      update((p) => ({ ...p, sessions: [...p.sessions, { ...s, at: Date.now() }].slice(-500) }));
    },
    [update],
  );

  const dismissWrong = useCallback(
    (wordId: string) => {
      update((p) => {
        const cur = p.words[wordId];
        if (!cur) return p;
        return { ...p, words: { ...p.words, [wordId]: { ...cur, streak: MASTER_STREAK, lastOk: true } } };
      });
    },
    [update],
  );

  const resetAll = useCallback(async () => {
    setProgress(EMPTY);
    await AsyncStorage.removeItem(KEY);
  }, []);

  const wrongIds = useMemo(
    () =>
      Object.entries(progress.words)
        .filter(([, s]) => s.w > 0 && s.streak < MASTER_STREAK)
        .sort((a, b) => b[1].last - a[1].last)
        .map(([id]) => id),
    [progress.words],
  );

  const value = useMemo<Ctx>(
    () => ({ progress, ready, record, addSession, wrongIds, dismissWrong, resetAll }),
    [progress, ready, record, addSession, wrongIds, dismissWrong, resetAll],
  );

  return <StoreContext.Provider value={value}>{children}</StoreContext.Provider>;
}

export function useStore(): Ctx {
  const ctx = useContext(StoreContext);
  if (!ctx) throw new Error('useStore must be used within StoreProvider');
  return ctx;
}

/** 단어장별 진행 요약 */
export function summarizeBook(progress: Progress, bookId: string, wordIds: string[]) {
  let studied = 0;
  let mastered = 0;
  let wrong = 0;
  for (const id of wordIds) {
    const s = progress.words[id];
    if (!s) continue;
    studied++;
    if (s.streak >= MASTER_STREAK || (s.w === 0 && s.c > 0)) mastered++;
    if (s.w > 0 && s.streak < MASTER_STREAK) wrong++;
  }
  const sessions = progress.sessions.filter((s) => s.bookId === bookId).length;
  return { studied, mastered, wrong, sessions };
}

export const modeAccuracy = (sessions: SessionRecord[], mode: Mode) => {
  const list = sessions.filter((s) => s.mode === mode);
  const total = list.reduce((a, s) => a + s.total, 0);
  const correct = list.reduce((a, s) => a + s.correct, 0);
  return { total, correct, rate: total ? Math.round((correct / total) * 100) : 0 };
};
