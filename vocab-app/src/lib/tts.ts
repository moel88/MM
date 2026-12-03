import * as Speech from 'expo-speech';

let lastSpoken = '';

/** 영단어 발음 재생. 이미 재생 중이면 끊고 다시 읽는다. */
export function speakWord(word: string, rate = 0.85) {
  lastSpoken = word;
  try {
    Speech.stop();
    Speech.speak(word, { language: 'en-US', rate, pitch: 1.0 });
  } catch {
    // 기기에 TTS 엔진이 없을 수 있음 – 조용히 무시
  }
}

export function repeatLast() {
  if (lastSpoken) speakWord(lastSpoken, 0.7);
}

export function stopSpeaking() {
  try {
    Speech.stop();
  } catch {}
}
