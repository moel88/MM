import AsyncStorage from '@react-native-async-storage/async-storage';
import { createAudioPlayer, setAudioModeAsync, type AudioPlayer } from 'expo-audio';
import * as Speech from 'expo-speech';
import { Platform } from 'react-native';

/**
 * 발음 재생
 *
 * 1) 온라인 사전(dictionaryapi.dev)의 원어민 녹음 mp3가 있으면 그것을 재생 (설정으로 끌 수 있음)
 * 2) 없거나 느리면 기기 TTS로 대체. TTS는 기기에 설치된 영어 음성 중 가장 품질 좋은 것을 자동 선택하고,
 *    설정 화면에서 직접 고를 수도 있다.
 */

type SpeechConfig = { voiceId: string | null; rate: number; onlineAudio: boolean };
let config: SpeechConfig = { voiceId: null, rate: 0.9, onlineAudio: true };
export function configureSpeech(next: SpeechConfig) {
  config = next;
}

// ---------- TTS 음성 ----------

export type EnglishVoice = Speech.Voice & { score: number; label: string };

let voiceCache: EnglishVoice[] | null = null;
let autoVoiceId: string | null = null;

const ACCENT: Record<string, string> = {
  'en-us': '미국',
  'en-gb': '영국',
  'en-au': '호주',
  'en-ca': '캐나다',
  'en-in': '인도',
  'en-ie': '아일랜드',
  'en-nz': '뉴질랜드',
  'en-za': '남아공',
};

function scoreVoice(v: Speech.Voice): number {
  const lang = (v.language ?? '').toLowerCase().replace('_', '-');
  const name = (v.identifier ?? '').toLowerCase();
  let s = 0;
  if (lang === 'en-us') s += 4;
  else if (lang === 'en-gb') s += 3;
  else if (lang.startsWith('en')) s += 1;
  if (v.quality === Speech.VoiceQuality.Enhanced) s += 4;
  if (name.includes('network')) s += 3; // Google TTS 네트워크 음성 = 가장 자연스러움
  if (name.endsWith('-language') || name.endsWith('-default')) s -= 2; // 일반(저품질) 음성
  if (name.includes('samsung') || name.includes('sfg')) s += 1;
  if (name.includes('neural') || name.includes('premium') || name.includes('siri')) s += 3;
  return s;
}

function labelVoice(v: Speech.Voice): string {
  const lang = (v.language ?? '').toLowerCase().replace('_', '-');
  const name = v.identifier ?? v.name ?? '';
  const accent = ACCENT[lang] ?? lang.toUpperCase();
  const quality = name.toLowerCase().includes('network')
    ? '고음질 · 온라인'
    : v.quality === Speech.VoiceQuality.Enhanced
      ? '고음질'
      : '기본';
  // en-us-x-iob-network → iob
  const m = name.match(/-x-([a-z0-9]+)-/i);
  const tag = m ? m[1].toUpperCase() : name.length > 18 ? name.slice(-6) : name;
  return `${accent} 영어 · ${quality} · ${tag}`;
}

export async function loadEnglishVoices(force = false): Promise<EnglishVoice[]> {
  if (voiceCache && !force) return voiceCache;
  try {
    const all = await Speech.getAvailableVoicesAsync();
    const en = all
      .filter((v) => (v.language ?? '').toLowerCase().startsWith('en'))
      .map((v) => ({ ...v, score: scoreVoice(v), label: labelVoice(v) }))
      .sort((a, b) => b.score - a.score || a.label.localeCompare(b.label));
    voiceCache = en;
    autoVoiceId = en[0]?.identifier ?? null;
    return en;
  } catch {
    voiceCache = [];
    return [];
  }
}

export function getAutoVoiceId() {
  return autoVoiceId;
}

/** 기기 TTS로 읽기 */
export function speakWithTts(word: string, rate = config.rate, voiceId?: string | null) {
  try {
    Speech.stop();
    const voice = voiceId === undefined ? (config.voiceId ?? autoVoiceId ?? undefined) : (voiceId ?? undefined);
    Speech.speak(word, { language: 'en-US', rate, pitch: 1.0, voice });
  } catch {
    // TTS 엔진이 없는 기기 – 무시
  }
}

// ---------- 온라인 원어민 발음 ----------

const PRON_KEY = 'vocab-master/pron/v1';
const urlCache = new Map<string, string>(); // word → mp3 url ('' = 없음)
let urlCacheLoaded = false;
let urlCacheDirty = false;

async function loadUrlCache() {
  if (urlCacheLoaded) return;
  urlCacheLoaded = true;
  try {
    const raw = await AsyncStorage.getItem(PRON_KEY);
    if (raw) for (const [k, v] of Object.entries(JSON.parse(raw) as Record<string, string>)) urlCache.set(k, v);
  } catch {}
}

let saveTimer: ReturnType<typeof setTimeout> | null = null;
function scheduleSaveUrlCache() {
  urlCacheDirty = true;
  if (saveTimer) return;
  saveTimer = setTimeout(() => {
    saveTimer = null;
    if (!urlCacheDirty) return;
    urlCacheDirty = false;
    const obj: Record<string, string> = {};
    let n = 0;
    for (const [k, v] of urlCache) {
      obj[k] = v;
      if (++n > 4000) break;
    }
    AsyncStorage.setItem(PRON_KEY, JSON.stringify(obj)).catch(() => {});
  }, 2000);
}

/** 사전 API에서 발음 mp3 URL 찾기. 없으면 '' */
async function resolvePronunciationUrl(word: string, timeoutMs: number): Promise<string> {
  const key = word.trim().toLowerCase();
  await loadUrlCache();
  const cached = urlCache.get(key);
  if (cached !== undefined) return cached;
  // 숙어/구는 사전에 녹음이 거의 없으므로 바로 TTS
  if (key.includes(' ') && key.split(' ').length > 2) return '';

  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), timeoutMs);
  try {
    const res = await fetch(`https://api.dictionaryapi.dev/api/v2/entries/en/${encodeURIComponent(key)}`, {
      signal: ctrl.signal,
    });
    if (!res.ok) {
      if (res.status === 404) {
        urlCache.set(key, '');
        scheduleSaveUrlCache();
      }
      return '';
    }
    const data = (await res.json()) as { phonetics?: { audio?: string }[] }[];
    const audios: string[] = [];
    for (const entry of data ?? []) for (const p of entry.phonetics ?? []) if (p.audio) audios.push(p.audio);
    const pick =
      audios.find((a) => /-us\.mp3$/i.test(a)) ?? audios.find((a) => /-uk\.mp3$/i.test(a)) ?? audios[0] ?? '';
    const url = pick.startsWith('//') ? `https:${pick}` : pick;
    urlCache.set(key, url);
    scheduleSaveUrlCache();
    return url;
  } catch {
    return ''; // 타임아웃/오프라인 – 캐시하지 않고 다음에 다시 시도
  } finally {
    clearTimeout(timer);
  }
}

let player: AudioPlayer | null = null;
let audioModeSet = false;
let playToken = 0;

async function ensurePlayer() {
  if (!audioModeSet) {
    audioModeSet = true;
    try {
      await setAudioModeAsync({ playsInSilentMode: true, interruptionMode: 'duckOthers' });
    } catch {}
  }
  if (!player) player = createAudioPlayer(null);
  return player;
}

async function playUrl(url: string): Promise<boolean> {
  try {
    const p = await ensurePlayer();
    p.replace({ uri: url });
    await p.seekTo(0);
    p.play();
    return true;
  } catch {
    return false;
  }
}

/** 다음 문제의 발음 URL을 미리 받아 두기 (지연 최소화) */
export function prefetchPronunciation(word: string) {
  if (!config.onlineAudio || Platform.OS === 'web') return;
  resolvePronunciationUrl(word, 4000).catch(() => {});
}

/**
 * 단어 발음 재생. 온라인 발음 설정이 켜져 있으면 녹음 → 실패 시 TTS.
 * @returns 'online' | 'tts'
 */
export async function pronounce(word: string, opts?: { slow?: boolean }): Promise<'online' | 'tts'> {
  const token = ++playToken;
  const rate = opts?.slow ? Math.max(0.5, config.rate - 0.25) : config.rate;
  if (config.onlineAudio && Platform.OS !== 'web' && !opts?.slow) {
    const url = await resolvePronunciationUrl(word, 2500);
    if (token !== playToken) return 'online'; // 그 사이 다른 단어 요청됨
    if (url && (await playUrl(url))) return 'online';
  }
  speakWithTts(word, rate);
  return 'tts';
}

/** 동기 호출용 (결과 무시) */
export function speakWord(word: string, opts?: { slow?: boolean }) {
  void pronounce(word, opts);
}

export function stopSpeaking() {
  playToken++;
  try {
    Speech.stop();
  } catch {}
  try {
    player?.pause();
  } catch {}
}
