import { Stack, useLocalSearchParams, useRouter } from 'expo-router';
import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { KeyboardAvoidingView, Platform, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { Button, Card, ProgressBar } from '../components/ui';
import { findWord, getBook, makeChoices, shuffle } from '../lib/books';
import { isCorrectAnswer } from '../lib/grading';
import { useStore } from '../lib/store';
import { colors, radius } from '../lib/theme';
import { isHearMode, isTypeMode, modeTitle, type Mode, type Word } from '../lib/types';
import { speakWord, stopSpeaking } from '../lib/tts';

type Params = {
  bookId?: string;
  days?: string;
  mode: Mode;
  plus?: string;
  limit?: string;
  /** '1'이면 오답노트 복습 */
  wrong?: string;
};

type Answer = { ok: boolean; input: string };

export default function StudyScreen() {
  const params = useLocalSearchParams<Params>();
  const router = useRouter();
  const { record, addSession, wrongIds } = useStore();
  const mode = (params.mode ?? 'see-choice') as Mode;
  const hear = isHearMode(mode);
  const typing = isTypeMode(mode);

  const days = useMemo(
    () =>
      params.days
        ? params.days
            .split(',')
            .map(Number)
            .filter((n) => !Number.isNaN(n))
        : [],
    [params.days],
  );

  // 문제 목록 (화면 진입 시 1회 생성; 초기 wrongIds 스냅샷 사용)
  const initialWords = useMemo<Word[]>(() => {
    if (params.wrong === '1') {
      return shuffle(wrongIds.map(findWord).filter((w): w is Word => !!w));
    }
    const book = params.bookId ? getBook(params.bookId) : undefined;
    if (!book) return [];
    const set = new Set(days);
    const includePlus = params.plus === '1';
    const pool = book.words.filter((w) => set.has(w.day) && (includePlus || !w.plus));
    const limit = Number(params.limit ?? 0);
    const shuffled = shuffle(pool);
    return limit > 0 ? shuffled.slice(0, limit) : shuffled;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const [queue, setQueue] = useState<Word[]>(initialWords);
  const [index, setIndex] = useState(0);
  const [answer, setAnswer] = useState<Answer | null>(null);
  const [results, setResults] = useState<{ word: Word; ok: boolean }[]>([]);
  const [input, setInput] = useState('');
  const [round, setRound] = useState(1);
  const inputRef = useRef<React.ComponentRef<typeof TextInput>>(null);
  const advanceTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  const current = queue[index];
  const finished = queue.length > 0 && index >= queue.length;

  // 보기 생성 (문제마다 고정)
  const choices = useMemo(() => {
    if (!current || typing) return [];
    const bookId = current.id.replace(/-\d+$/, '');
    const book = getBook(bookId);
    if (!book) return [current.meaning];
    const pool = params.wrong === '1' ? book.words : queue;
    return makeChoices(current, pool, book);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [current?.id, typing]);

  // 듣기 모드: 문제 바뀌면 자동 재생
  useEffect(() => {
    if (current && hear) {
      const t = setTimeout(() => speakWord(current.word), 250);
      return () => clearTimeout(t);
    }
  }, [current?.id, hear, current]);

  // 쓰기 모드: 입력창 포커스
  useEffect(() => {
    if (current && typing && !answer) {
      const t = setTimeout(() => inputRef.current?.focus(), 150);
      return () => clearTimeout(t);
    }
  }, [current?.id, typing, answer, current]);

  // 세션 완료 시 기록
  const sessionSaved = useRef(false);
  useEffect(() => {
    if (finished && !sessionSaved.current) {
      sessionSaved.current = true;
      addSession({
        bookId: params.wrong === '1' ? 'wrong' : (params.bookId ?? ''),
        days,
        mode,
        total: results.length,
        correct: results.filter((r) => r.ok).length,
      });
    }
  }, [finished, results, addSession, params.bookId, params.wrong, days, mode]);

  useEffect(
    () => () => {
      stopSpeaking();
      if (advanceTimer.current) clearTimeout(advanceTimer.current);
    },
    [],
  );

  const goNext = useCallback(() => {
    if (advanceTimer.current) clearTimeout(advanceTimer.current);
    advanceTimer.current = null;
    setAnswer(null);
    setInput('');
    setIndex((i) => i + 1);
  }, []);

  const submit = useCallback(
    (ok: boolean, inputText: string) => {
      if (!current || answer) return;
      setAnswer({ ok, input: inputText });
      setResults((r) => [...r, { word: current, ok }]);
      record(current.id, ok);
      if (hear) speakWord(current.word); // 정답 공개 후 한 번 더 들려주기
      if (ok) advanceTimer.current = setTimeout(goNext, 900);
    },
    [current, answer, record, hear, goNext],
  );

  const onChoose = (choice: string) => submit(choice === current.meaning, choice);
  const onTypeSubmit = () => {
    if (!input.trim()) return;
    submit(isCorrectAnswer(input, current.meaning), input);
  };
  /** 주관식에서 오답 처리됐지만 사실 맞았을 때 */
  const overrideCorrect = () => {
    if (!current || !answer || answer.ok) return;
    setAnswer({ ...answer, ok: true });
    setResults((r) => r.map((x, i) => (i === r.length - 1 ? { ...x, ok: true } : x)));
    record(current.id, true); // 직전 오답 기록을 상쇄 (streak 1)
  };

  const restart = (words: Word[]) => {
    sessionSaved.current = false;
    setQueue(shuffle(words));
    setIndex(0);
    setAnswer(null);
    setResults([]);
    setInput('');
    setRound((r) => r + 1);
  };

  const title = params.wrong === '1' ? `오답 복습 · ${modeTitle(mode)}` : modeTitle(mode);

  if (queue.length === 0) {
    return (
      <View style={styles.center}>
        <Stack.Screen options={{ title }} />
        <Text style={styles.emptyText}>학습할 단어가 없습니다.</Text>
        <Button title="돌아가기" variant="secondary" onPress={() => router.back()} />
      </View>
    );
  }

  if (finished) {
    const correct = results.filter((r) => r.ok).length;
    const wrong = results.filter((r) => !r.ok).map((r) => r.word);
    const pct = Math.round((correct / results.length) * 100);
    return (
      <ScrollView contentContainerStyle={styles.container}>
        <Stack.Screen options={{ title: '결과' }} />
        <Card style={{ alignItems: 'center', paddingVertical: 28 }}>
          <Text style={styles.resultEmoji}>{pct === 100 ? '🏆' : pct >= 80 ? '🎉' : pct >= 50 ? '💪' : '📚'}</Text>
          <Text style={styles.resultPct}>{pct}%</Text>
          <Text style={styles.resultSub}>
            {results.length}문제 중 {correct}개 정답{round > 1 ? ` · ${round}회차` : ''}
          </Text>
        </Card>

        {wrong.length > 0 && (
          <Card style={{ marginTop: 12 }}>
            <Text style={styles.wrongTitle}>틀린 단어 {wrong.length}개</Text>
            {wrong.map((w) => (
              <Pressable key={w.id} style={styles.wrongRow} onPress={() => speakWord(w.word)}>
                <View style={{ flex: 1 }}>
                  <Text style={styles.wrongWord}>{w.word}</Text>
                  <Text style={styles.wrongMeaning}>{w.full ?? w.meaning}</Text>
                </View>
                <Text style={styles.speakerSmall}>🔊</Text>
              </Pressable>
            ))}
          </Card>
        )}

        <View style={{ gap: 10, marginTop: 16 }}>
          {wrong.length > 0 && <Button title={`틀린 ${wrong.length}단어 다시 풀기`} onPress={() => restart(wrong)} />}
          <Button title="처음부터 다시" variant="secondary" onPress={() => restart(initialWords)} />
          <Button title="완료" variant="ghost" onPress={() => router.back()} />
        </View>
        <View style={{ height: 24 }} />
      </ScrollView>
    );
  }

  const revealWord = !hear || !!answer;

  return (
    <KeyboardAvoidingView
      style={{ flex: 1 }}
      behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      keyboardVerticalOffset={Platform.OS === 'ios' ? 100 : 0}
    >
      <Stack.Screen options={{ title }} />
      <ScrollView contentContainerStyle={styles.container} keyboardShouldPersistTaps="handled">
        <View style={styles.progressRow}>
          <Text style={styles.progressText}>
            {index + 1} / {queue.length}
          </Text>
          <Text style={[styles.progressText, { color: colors.success }]}>
            ✓ {results.filter((r) => r.ok).length}
            {'   '}
            <Text style={{ color: colors.danger }}>✗ {results.filter((r) => !r.ok).length}</Text>
          </Text>
        </View>
        <ProgressBar value={index / queue.length} />

        <Card style={styles.question}>
          {current.day > 0 && (
            <Text style={styles.dayLabel}>
              Day {current.day}
              {current.plus ? ' +Plus' : ''}
            </Text>
          )}
          {revealWord ? (
            <Text style={styles.word} adjustsFontSizeToFit numberOfLines={2}>
              {current.word}
            </Text>
          ) : (
            <Text style={styles.hiddenWord}>• • • • •</Text>
          )}
          {hear && (
            <Pressable onPress={() => speakWord(current.word, 0.75)} style={styles.speakBtn}>
              <Text style={styles.speakText}>🔊 다시 듣기</Text>
            </Pressable>
          )}
          {!hear && (
            <Pressable onPress={() => speakWord(current.word)} hitSlop={10} style={{ marginTop: 6 }}>
              <Text style={styles.speakerSmall}>🔊</Text>
            </Pressable>
          )}
          {answer && (
            <View style={[styles.feedback, { backgroundColor: answer.ok ? colors.successSoft : colors.dangerSoft }]}>
              <Text style={[styles.feedbackTitle, { color: answer.ok ? colors.success : colors.danger }]}>
                {answer.ok ? '정답!' : '오답'}
              </Text>
              <Text style={styles.feedbackMeaning}>{current.meaning}</Text>
              {current.full && current.full !== current.meaning && (
                <Text style={styles.feedbackFull}>{current.full}</Text>
              )}
            </View>
          )}
        </Card>

        {typing ? (
          <View style={{ gap: 10 }}>
            <TextInput
              ref={inputRef}
              testID="answer-input"
              style={[
                styles.input,
                answer && {
                  borderColor: answer.ok ? colors.success : colors.danger,
                  color: answer.ok ? colors.success : colors.danger,
                },
              ]}
              placeholder="뜻을 입력하세요"
              placeholderTextColor="#9CA3AF"
              value={input}
              onChangeText={setInput}
              editable={!answer}
              onSubmitEditing={onTypeSubmit}
              returnKeyType="done"
              blurOnSubmit={false}
              autoCorrect={false}
              autoCapitalize="none"
            />
            {!answer ? (
              <Button title="확인" onPress={onTypeSubmit} disabled={!input.trim()} />
            ) : (
              <>
                {!answer.ok && (
                  <Button title="사실 맞았어요 (정답 처리)" variant="secondary" onPress={overrideCorrect} />
                )}
                <Button title="다음 →" onPress={goNext} />
              </>
            )}
          </View>
        ) : (
          <View style={{ gap: 10 }}>
            {choices.map((c, i) => {
              const isAnswer = c === current.meaning;
              const chosen = answer?.input === c;
              let bg = colors.card;
              let border = colors.border;
              let fg = colors.text;
              if (answer) {
                if (isAnswer) {
                  bg = colors.successSoft;
                  border = colors.success;
                  fg = colors.success;
                } else if (chosen) {
                  bg = colors.dangerSoft;
                  border = colors.danger;
                  fg = colors.danger;
                }
              }
              return (
                <Pressable
                  key={`${current.id}-${i}`}
                  testID={`choice-${i}`}
                  onPress={() => onChoose(c)}
                  disabled={!!answer}
                  style={({ pressed }) => [
                    styles.choice,
                    { backgroundColor: bg, borderColor: border },
                    pressed && !answer && { backgroundColor: colors.primarySoft, borderColor: colors.primary },
                  ]}
                >
                  <View style={styles.choiceNum}>
                    <Text style={styles.choiceNumText}>{i + 1}</Text>
                  </View>
                  <Text style={[styles.choiceText, { color: fg }]}>{c}</Text>
                </Pressable>
              );
            })}
            {answer && !answer.ok && <Button title="다음 →" onPress={goNext} style={{ marginTop: 4 }} />}
          </View>
        )}
        <View style={{ height: 40 }} />
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 16, padding: 24 },
  emptyText: { color: colors.muted, fontSize: 16 },
  progressRow: { flexDirection: 'row', justifyContent: 'space-between', marginBottom: 8 },
  progressText: { fontSize: 13, fontWeight: '700', color: colors.muted },
  question: {
    alignItems: 'center',
    marginTop: 16,
    marginBottom: 16,
    paddingVertical: 28,
    minHeight: 180,
    justifyContent: 'center',
  },
  dayLabel: { fontSize: 12, color: colors.muted, fontWeight: '700', marginBottom: 8 },
  word: { fontSize: 36, fontWeight: '800', color: colors.text, textAlign: 'center' },
  hiddenWord: { fontSize: 30, color: colors.border, letterSpacing: 4 },
  speakBtn: {
    marginTop: 14,
    backgroundColor: colors.primarySoft,
    paddingHorizontal: 18,
    paddingVertical: 10,
    borderRadius: 999,
  },
  speakText: { color: colors.primary, fontWeight: '800', fontSize: 15 },
  speakerSmall: { fontSize: 20 },
  feedback: { marginTop: 16, padding: 12, borderRadius: radius.md, alignSelf: 'stretch', alignItems: 'center' },
  feedbackTitle: { fontSize: 14, fontWeight: '800', marginBottom: 4 },
  feedbackMeaning: { fontSize: 17, fontWeight: '700', color: colors.text, textAlign: 'center' },
  feedbackFull: { fontSize: 13, color: colors.muted, marginTop: 4, textAlign: 'center' },
  input: {
    backgroundColor: colors.card,
    borderWidth: 2,
    borderColor: colors.border,
    borderRadius: radius.md,
    paddingHorizontal: 16,
    paddingVertical: 14,
    fontSize: 18,
    color: colors.text,
  },
  choice: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: colors.card,
    borderWidth: 2,
    borderColor: colors.border,
    borderRadius: radius.md,
    paddingVertical: 14,
    paddingHorizontal: 14,
    gap: 12,
  },
  choiceNum: {
    width: 26,
    height: 26,
    borderRadius: 13,
    backgroundColor: colors.bg,
    alignItems: 'center',
    justifyContent: 'center',
  },
  choiceNumText: { fontSize: 13, fontWeight: '800', color: colors.muted },
  choiceText: { flex: 1, fontSize: 16, fontWeight: '600', lineHeight: 22 },
  resultEmoji: { fontSize: 48 },
  resultPct: { fontSize: 44, fontWeight: '800', color: colors.primary, marginTop: 8 },
  resultSub: { color: colors.muted, marginTop: 4 },
  wrongTitle: { fontSize: 16, fontWeight: '800', color: colors.danger, marginBottom: 8 },
  wrongRow: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingVertical: 10,
    borderTopWidth: 1,
    borderTopColor: colors.border,
  },
  wrongWord: { fontSize: 17, fontWeight: '700', color: colors.text },
  wrongMeaning: { fontSize: 14, color: colors.muted, marginTop: 2 },
});
