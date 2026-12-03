import AsyncStorage from '@react-native-async-storage/async-storage';
import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { configureSpeech } from './tts';

const KEY = 'vocab-master/settings/v1';

export type Settings = {
  /** 선택한 TTS 음성 identifier (null이면 자동 선택) */
  voiceId: string | null;
  /** 발음 속도 0.6 ~ 1.2 */
  rate: number;
  /** 글자 크기 배율 */
  textScale: number;
  /** 듣기 모드에서 문제 표시 시 자동 재생 */
  autoSpeak: boolean;
  /** 온라인 사전의 원어민 녹음 발음을 우선 사용 */
  onlineAudio: boolean;
};

export const DEFAULT_SETTINGS: Settings = {
  voiceId: null,
  rate: 0.9,
  textScale: 1,
  autoSpeak: true,
  onlineAudio: true,
};

export const TEXT_SCALES: { value: number; label: string }[] = [
  { value: 1, label: '보통' },
  { value: 1.15, label: '크게' },
  { value: 1.3, label: '아주 크게' },
];

export const RATES: { value: number; label: string }[] = [
  { value: 0.7, label: '느리게' },
  { value: 0.9, label: '보통' },
  { value: 1.05, label: '빠르게' },
];

type Ctx = {
  settings: Settings;
  ready: boolean;
  set: <K extends keyof Settings>(key: K, value: Settings[K]) => void;
};

const SettingsContext = createContext<Ctx | null>(null);

export function SettingsProvider({ children }: { children: React.ReactNode }) {
  const [settings, setSettings] = useState<Settings>(DEFAULT_SETTINGS);
  const [ready, setReady] = useState(false);
  const loaded = useRef(false);

  useEffect(() => {
    AsyncStorage.getItem(KEY)
      .then((raw) => {
        if (raw) setSettings({ ...DEFAULT_SETTINGS, ...(JSON.parse(raw) as Partial<Settings>) });
      })
      .catch(() => {})
      .finally(() => {
        loaded.current = true;
        setReady(true);
      });
  }, []);

  useEffect(() => {
    configureSpeech({ voiceId: settings.voiceId, rate: settings.rate, onlineAudio: settings.onlineAudio });
    if (!loaded.current) return;
    AsyncStorage.setItem(KEY, JSON.stringify(settings)).catch(() => {});
  }, [settings]);

  const set = useCallback(<K extends keyof Settings>(key: K, value: Settings[K]) => {
    setSettings((prev) => ({ ...prev, [key]: value }));
  }, []);

  const value = useMemo<Ctx>(() => ({ settings, ready, set }), [settings, ready, set]);
  return <SettingsContext.Provider value={value}>{children}</SettingsContext.Provider>;
}

export function useSettings(): Ctx {
  const ctx = useContext(SettingsContext);
  if (!ctx) throw new Error('useSettings must be used within SettingsProvider');
  return ctx;
}

/** 글자 크기 배율 */
export function useTextScale(): number {
  return useSettings().settings.textScale;
}
