import { Ionicons } from '@expo/vector-icons';
import { LinearGradient } from 'expo-linear-gradient';
import { Stack, useLocalSearchParams, useRouter } from 'expo-router';
import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useHeaderHeight } from 'expo-router/react-navigation';
import {
  Image,
  Keyboard,
  KeyboardAvoidingView,
  Pressable,
  ScrollView,
  StyleSheet,
  TextInput,
  View,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { Butterflies, Glow } from '../components/Decor';
import { Button, Card, ProgressBar, Tag, Txt } from '../components/ui';
import { displayMeaning, findWord, getBook, makeChoices, shuffle } from '../lib/books';
import { reaction, resultLine } from '../lib/character';
import { explainWrongAnswer } from '../lib/explain';
import { isCorrectAnswer } from '../lib/grading';
import { useSettings } from '../lib/settings';
import { useStore } from '../lib/store';
import { colors, fonts, radius, shadowLg, w } from '../lib/theme';
import { prefetchPronunciation, speakWord, stopSpeaking } from '../lib/tts';
import { isHearMode, isTypeMode, modeTitle, type Mode, type Word } from '../lib/types';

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
const LETTERS = ['A', 'B', 'C', 'D'];

export default function StudyScreen() {
  const params = useLocalSearchParams<Params>();
  const router = useRouter();
  const { record, addSession, wrongIds } = useStore();
  const { settings } = useSettings();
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

  // 문제 목록 (화면 진입 시 1회 생성)
  const initialWords = useMemo<Word[]>(() => {
    if (params.wrong === '1') {
      return shuffle(wrongIds.map(findWord).filter((x): x is Word => !!x));
    }
    const book = params.bookId ? getBook(params.bookId) : undefined;
    if (!book) return [];
    const set = new Set(days);
    const includePlus = params.plus === '1';
    const pool = book.words.filter((x) => set.has(x.day) && (includePlus || !x.plus));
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
  const [speaking, setSpeaking] = useState(false);
  const inputRef = useRef<React.ComponentRef<typeof TextInput>>(null);
  const scrollRef = useRef<React.ComponentRef<typeof ScrollView>>(null);
  const headerHeight = useHeaderHeight();
  const insets = useSafeAreaInsets();
  const [kbVisible, setKbVisible] = useState(false);

  // 키보드가 올라오면 문제 카드/피드백이 가려지지 않도록 아래로 스크롤
  useEffect(() => {
    const show = Keyboard.addListener('keyboardDidShow', () => {
      setKbVisible(true);
      setTimeout(() => scrollRef.current?.scrollToEnd({ animated: true }), 50);
    });
    const hide = Keyboard.addListener('keyboardDidHide', () => setKbVisible(false));
    return () => {
      show.remove();
      hide.remove();
    };
  }, []);
  const advanceTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  const current = queue[index];
  const finished = queue.length > 0 && index >= queue.length;

  const choices = useMemo(() => {
    if (!current || typing) return [];
    const bookId = current.id.replace(/-\d+$/, '');
    const book = getBook(bookId);
    if (!book) return [current.meaning];
    const pool = params.wrong === '1' ? book.words : queue;
    return makeChoices(current, pool, book);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [current?.id, typing]);

  // 쓰기 모드 오답 분석 (왜 틀렸는지 / 왜 안 어울리는지 / 어떤 단어에 어울리는지)
  const explanation = useMemo(() => {
    if (!current || !typing || !answer || answer.ok) return null;
    try {
      return explainWrongAnswer(answer.input, current);
    } catch {
      return null;
    }
  }, [current, typing, answer]);

  const play = useCallback(
    (slow = false) => {
      if (!current) return;
      setSpeaking(true);
      speakWord(current.word, { slow });
      setTimeout(() => setSpeaking(false), 900);
    },
    [current],
  );

  // 듣기 모드: 문제 바뀌면 자동 재생 + 다음 단어 발음 미리 받기
  useEffect(() => {
    if (!current) return;
    const next = queue[index + 1];
    if (next) prefetchPronunciation(next.word);
    if (hear && settings.autoSpeak) {
      const t = setTimeout(() => play(), 200);
      return () => clearTimeout(t);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [current?.id]);

  useEffect(() => {
    if (current && typing && !answer) {
      const t = setTimeout(() => inputRef.current?.focus(), 150);
      return () => clearTimeout(t);
    }
  }, [current?.id, typing, answer, current]);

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
      setTimeout(() => scrollRef.current?.scrollToEnd({ animated: true }), 50);
      record(current.id, ok);
      if (hear) speakWord(current.word); // 정답 공개 후 한 번 더
      if (ok) advanceTimer.current = setTimeout(goNext, 1000);
    },
    [current, answer, record, hear, goNext],
  );

  const onChoose = (choice: string) => submit(choice === displayMeaning(current.meaning), choice);
  const onTypeSubmit = () => {
    if (!input.trim()) return;
    submit(isCorrectAnswer(input, current.meaning, current.full), input);
  };
  const overrideCorrect = () => {
    if (!current || !answer || answer.ok) return;
    setAnswer({ ...answer, ok: true });
    setResults((r) => r.map((x, i) => (i === r.length - 1 ? { ...x, ok: true } : x)));
    record(current.id, true);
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
        <Txt style={styles.emptyText}>학습할 단어가 없습니다.</Txt>
        <Button title="돌아가기" variant="secondary" onPress={() => router.back()} />
      </View>
    );
  }

  if (finished) {
    const correct = results.filter((r) => r.ok).length;
    const wrong = results.filter((r) => !r.ok).map((r) => r.word);
    const pct = Math.round((correct / results.length) * 100);
    const r = resultLine(pct);
    const grad: readonly [string, string] =
      pct >= 80 ? ['#2F6B5A', '#3E8E7E'] : pct >= 50 ? ['#5B3F8C', '#8B5CB8'] : ['#4A2A5E', '#6E3A6A'];
    return (
      <ScrollView contentContainerStyle={styles.container}>
        <Stack.Screen options={{ title: '결과' }} />
        <LinearGradient colors={grad} start={{ x: 0, y: 0 }} end={{ x: 1, y: 1 }} style={styles.resultCard}>
          <Butterflies />
          <Glow style={{ right: -40, top: -50 }} color={colors.accent} size={180} />
          <View style={{ flex: 1, paddingRight: 8 }}>
            <Txt scale={false} style={styles.resultMsg}>
              {r.title}
            </Txt>
            <Txt scale={false} style={styles.resultPct}>
              {pct}%
            </Txt>
            <Txt scale={false} style={styles.resultSub}>
              {results.length}문제 중 {correct}개 정답{round > 1 ? ` · ${round}회차` : ''}
            </Txt>
            <View style={styles.resultBubble}>
              <Txt style={styles.resultLine}>“{r.line}”</Txt>
            </View>
          </View>
          {r.cutout ? (
            <Image source={r.image} style={styles.resultCutout} resizeMode="contain" />
          ) : (
            <Image source={r.image} style={styles.resultImage} resizeMode="cover" />
          )}
        </LinearGradient>

        {wrong.length > 0 && (
          <Card style={{ marginTop: 14, paddingVertical: 8 }}>
            <Txt style={styles.wrongTitle}>틀린 단어 {wrong.length}개</Txt>
            {wrong.map((x, i) => (
              <Pressable
                key={x.id}
                style={[styles.wrongRow, i > 0 && styles.wrongBorder]}
                onPress={() => speakWord(x.word)}
              >
                <View style={{ flex: 1 }}>
                  <Txt style={styles.wrongWord}>{x.word}</Txt>
                  <Txt style={styles.wrongMeaning}>{x.full ?? x.meaning}</Txt>
                </View>
                <Ionicons name="volume-medium" size={20} color={colors.primary} />
              </Pressable>
            ))}
          </Card>
        )}

        <View style={{ gap: 10, marginTop: 18 }}>
          {wrong.length > 0 && (
            <Button title={`틀린 ${wrong.length}단어 다시 풀기`} icon="refresh" onPress={() => restart(wrong)} />
          )}
          <Button title="처음부터 다시" variant="secondary" onPress={() => restart(initialWords)} />
          <Button title="완료" variant="ghost" onPress={() => router.back()} />
        </View>
        <View style={{ height: 24 }} />
      </ScrollView>
    );
  }

  const revealWord = !hear || !!answer;
  const okCount = results.filter((r) => r.ok).length;
  const ngCount = results.length - okCount;

  return (
    <KeyboardAvoidingView style={{ flex: 1 }} behavior="padding" keyboardVerticalOffset={headerHeight}>
      <Stack.Screen options={{ title }} />
      <ScrollView
        ref={scrollRef}
        style={{ flex: 1 }}
        contentContainerStyle={styles.container}
        keyboardShouldPersistTaps="handled"
        keyboardDismissMode="none"
      >
        <View style={styles.progressRow}>
          <Txt style={styles.progressText}>
            <Txt style={[styles.progressText, { color: colors.text }]}>{index + 1}</Txt> / {queue.length}
          </Txt>
          <View style={{ flexDirection: 'row', gap: 10 }}>
            <Pill icon="checkmark-circle" color={colors.success} bg={colors.successSoft} value={okCount} />
            <Pill icon="close-circle" color={colors.danger} bg={colors.dangerSoft} value={ngCount} />
          </View>
        </View>
        <ProgressBar value={index / queue.length} height={6} />

        <Card style={styles.question}>
          <Txt style={styles.dayLabel}>
            Day {current.day}
            {current.plus ? ' · Plus' : ''}
          </Txt>
          {revealWord ? (
            <Txt style={styles.word} adjustsFontSizeToFit numberOfLines={2}>
              {current.word}
            </Txt>
          ) : (
            <Pressable onPress={() => play()} style={styles.bigPlay}>
              <LinearGradient colors={[...colors.gradient]} style={styles.bigPlayInner}>
                <Ionicons name={speaking ? 'volume-high' : 'play'} size={40} color="#fff" />
              </LinearGradient>
            </Pressable>
          )}
          <View style={styles.speakRow}>
            <Pressable
              onPress={() => play()}
              style={[styles.speakBtn, speaking && { backgroundColor: colors.primary }]}
            >
              <Ionicons name="volume-high" size={18} color={speaking ? '#fff' : colors.primary} />
              <Txt scale={false} style={[styles.speakText, speaking && { color: '#fff' }]}>
                {hear ? '다시 듣기' : '발음'}
              </Txt>
            </Pressable>
            <Pressable onPress={() => play(true)} style={styles.speakBtnGhost}>
              <Ionicons name="hourglass-outline" size={16} color={colors.text2} />
              <Txt scale={false} style={styles.speakTextGhost}>
                천천히
              </Txt>
            </Pressable>
          </View>
          {answer && (
            <View style={[styles.feedback, { backgroundColor: answer.ok ? colors.successSoft : colors.dangerSoft }]}>
              <View style={{ flexDirection: 'row', alignItems: 'center', gap: 6 }}>
                <Ionicons
                  name={answer.ok ? 'checkmark-circle' : 'close-circle'}
                  size={18}
                  color={answer.ok ? colors.success : colors.danger}
                />
                <Txt style={[styles.feedbackTitle, { color: answer.ok ? colors.success : colors.danger }]}>
                  {answer.ok ? '정답' : '오답'}
                </Txt>
              </View>
              <Txt style={styles.feedbackMeaning}>{displayMeaning(current.meaning)}</Txt>
              {(current.full ?? current.meaning) !== displayMeaning(current.meaning) && (
                <Txt style={styles.feedbackFull}>{current.full ?? current.meaning}</Txt>
              )}
              <View style={styles.reactionRow}>
                <Image source={reaction(answer.ok, index).sticker} style={styles.reactionSticker} />
                <Txt style={styles.reactionText}>{reaction(answer.ok, index).line}</Txt>
              </View>
              {explanation && (
                <View style={styles.explainBox} testID="explanation">
                  <View style={styles.explainHead}>
                    <Ionicons name="search" size={14} color={colors.gold} />
                    <Txt scale={false} style={styles.explainLabel}>
                      왜 틀렸나요?
                    </Txt>
                  </View>
                  <Txt style={styles.explainTitle}>{explanation.reason.title}</Txt>
                  <Txt style={styles.explainText}>{explanation.reason.detail}</Txt>

                  <View style={[styles.explainHead, { marginTop: 12 }]}>
                    <Ionicons name="git-compare-outline" size={14} color={colors.gold} />
                    <Txt scale={false} style={styles.explainLabel}>
                      왜 안 어울리나요?
                    </Txt>
                  </View>
                  <Txt style={styles.explainText}>{explanation.mismatch}</Txt>

                  {explanation.better.length > 0 && (
                    <>
                      <View style={[styles.explainHead, { marginTop: 12 }]}>
                        <Ionicons name="bulb-outline" size={14} color={colors.gold} />
                        <Txt scale={false} style={styles.explainLabel}>
                          {explanation.kind === 'unknown' && explanation.betterNote
                            ? '헷갈리기 쉬운 단어'
                            : '이 뜻이 어울리는 단어'}
                        </Txt>
                      </View>
                      {!!explanation.betterNote && <Txt style={styles.explainText}>{explanation.betterNote}</Txt>}
                      {explanation.better.map((m) => (
                        <Pressable
                          key={m.word.id}
                          onPress={() => speakWord(m.word.word)}
                          style={({ pressed }) => [styles.betterRow, pressed && { opacity: 0.7 }]}
                        >
                          <Ionicons name="volume-medium" size={16} color={colors.primary} />
                          <View style={{ flex: 1 }}>
                            <View style={{ flexDirection: 'row', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
                              <Txt style={styles.betterWord}>{m.word.word}</Txt>
                              {m.lookalike && <Tag label="철자 비슷" color={colors.accent} />}
                              {m.sameDay && <Tag label="같은 Day" color={colors.primary} />}
                            </View>
                            <Txt style={styles.betterMeaning}>{m.word.full ?? m.word.meaning}</Txt>
                            <Txt scale={false} style={styles.betterMeta}>
                              {m.bookTitle} · Day {m.word.day}
                            </Txt>
                          </View>
                        </Pressable>
                      ))}
                    </>
                  )}
                </View>
              )}
            </View>
          )}
        </Card>

        {!typing && (
          <View style={{ gap: 10 }}>
            {choices.map((c, i) => {
              const isAnswer = c === displayMeaning(current.meaning);
              const chosen = answer?.input === c;
              let bg = colors.card;
              let border = colors.card;
              let fg = colors.text;
              let badgeBg = colors.bg;
              let badgeFg = colors.text2;
              if (answer) {
                if (isAnswer) {
                  bg = colors.successSoft;
                  border = colors.success;
                  fg = colors.success;
                  badgeBg = colors.success;
                  badgeFg = '#fff';
                } else if (chosen) {
                  bg = colors.dangerSoft;
                  border = colors.danger;
                  fg = colors.danger;
                  badgeBg = colors.danger;
                  badgeFg = '#fff';
                } else {
                  fg = colors.muted;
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
                  <View style={[styles.choiceBadge, { backgroundColor: badgeBg }]}>
                    <Txt scale={false} style={[styles.choiceBadgeText, { color: badgeFg }]}>
                      {LETTERS[i]}
                    </Txt>
                  </View>
                  <Txt style={[styles.choiceText, { color: fg }]}>{c}</Txt>
                </Pressable>
              );
            })}
            {answer && !answer.ok && (
              <Button title="다음" icon="arrow-forward" onPress={goNext} style={{ marginTop: 4 }} />
            )}
          </View>
        )}
        <View style={{ height: typing ? 12 : 40 }} />
      </ScrollView>
      {typing && (
        <View style={[styles.bottomBar, { paddingBottom: kbVisible ? 10 : Math.max(insets.bottom, 10) }]}>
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
              placeholderTextColor={colors.muted}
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
                  <Button
                    title="사실 맞았어요 (정답 처리)"
                    icon="checkmark"
                    variant="secondary"
                    onPress={overrideCorrect}
                  />
                )}
                <Button title="다음" icon="arrow-forward" onPress={goNext} />
              </>
            )}
          </View>
        </View>
      )}
    </KeyboardAvoidingView>
  );
}

function Pill({
  icon,
  color,
  bg,
  value,
}: {
  icon: React.ComponentProps<typeof Ionicons>['name'];
  color: string;
  bg: string;
  value: number;
}) {
  return (
    <View style={[styles.pill, { backgroundColor: bg }]}>
      <Ionicons name={icon} size={14} color={color} />
      <Txt scale={false} style={[styles.pillText, { color }]}>
        {value}
      </Txt>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 16, padding: 24 },
  emptyText: { color: colors.muted, fontSize: 16 },
  progressRow: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 },
  progressText: { fontSize: 15, ...w.bold, color: colors.muted },
  pill: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    paddingHorizontal: 9,
    paddingVertical: 4,
    borderRadius: 999,
  },
  pillText: { fontSize: 13, ...w.bold },
  question: {
    alignItems: 'center',
    marginTop: 18,
    marginBottom: 18,
    paddingVertical: 30,
    paddingHorizontal: 20,
    minHeight: 220,
    justifyContent: 'center',
    borderRadius: radius.xl,
    ...shadowLg,
  },
  dayLabel: { fontSize: 12, color: colors.muted, ...w.bold, letterSpacing: 0.6, textTransform: 'uppercase' },
  word: {
    fontSize: 42,
    fontFamily: fonts.bold,
    color: colors.text,
    textAlign: 'center',
    marginTop: 10,
    letterSpacing: -0.5,
  },
  bigPlay: { marginTop: 14, marginBottom: 4 },
  bigPlayInner: { width: 96, height: 96, borderRadius: 48, alignItems: 'center', justifyContent: 'center' },
  speakRow: { flexDirection: 'row', gap: 8, marginTop: 16 },
  speakBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    backgroundColor: colors.primarySoft,
    paddingHorizontal: 16,
    paddingVertical: 10,
    borderRadius: 999,
  },
  speakText: { color: colors.primary, ...w.bold, fontSize: 14 },
  speakBtnGhost: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    backgroundColor: colors.bg,
    paddingHorizontal: 14,
    paddingVertical: 10,
    borderRadius: 999,
  },
  speakTextGhost: { color: colors.text2, ...w.semibold, fontSize: 13 },
  feedback: { marginTop: 18, padding: 14, borderRadius: radius.md, alignSelf: 'stretch', alignItems: 'center' },
  feedbackTitle: { fontSize: 14, ...w.bold },
  feedbackMeaning: { fontSize: 19, ...w.bold, color: colors.text, textAlign: 'center', marginTop: 6, lineHeight: 27 },
  feedbackFull: { fontSize: 14, color: colors.text2, marginTop: 4, textAlign: 'center', lineHeight: 20 },
  bottomBar: {
    paddingHorizontal: 16,
    paddingTop: 10,
    backgroundColor: colors.bg,
    borderTopWidth: 1,
    borderTopColor: colors.border,
  },
  input: {
    backgroundColor: colors.card,
    borderWidth: 2,
    borderColor: colors.border,
    borderRadius: radius.md,
    paddingHorizontal: 18,
    paddingVertical: 16,
    fontSize: 19,
    fontFamily: fonts.medium,
    color: colors.text,
  },
  choice: {
    flexDirection: 'row',
    alignItems: 'center',
    borderWidth: 2,
    borderRadius: radius.md,
    paddingVertical: 15,
    paddingHorizontal: 14,
    gap: 12,
  },
  choiceBadge: { width: 30, height: 30, borderRadius: 10, alignItems: 'center', justifyContent: 'center' },
  choiceBadgeText: { fontSize: 13, ...w.bold },
  choiceText: { flex: 1, fontSize: 17, ...w.semibold, lineHeight: 25 },
  resultCard: {
    borderRadius: radius.xl,
    flexDirection: 'row',
    overflow: 'hidden',
    height: 264,
    paddingLeft: 22,
    paddingVertical: 22,
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.12)',
    ...shadowLg,
  },
  resultMsg: { color: 'rgba(255,255,255,0.85)', fontSize: 15, ...w.semibold },
  resultPct: { color: '#fff', fontSize: 52, ...w.bold, marginTop: 2, letterSpacing: -1 },
  resultSub: { color: 'rgba(255,255,255,0.85)', marginTop: 2, fontSize: 13, ...w.medium },
  resultBubble: {
    marginTop: 14,
    backgroundColor: 'rgba(255,255,255,0.12)',
    borderRadius: 14,
    padding: 10,
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.14)',
  },
  resultLine: { fontSize: 13, lineHeight: 19, color: '#fff', ...w.medium },
  resultImage: { width: 140, height: 264, marginTop: -22, marginBottom: -22 },
  resultCutout: { width: 150, height: 250, marginTop: -10, marginBottom: -22, marginRight: -6 },
  reactionRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    marginTop: 12,
    paddingTop: 10,
    borderTopWidth: 1,
    borderTopColor: 'rgba(255,255,255,0.12)',
    alignSelf: 'stretch',
  },
  reactionSticker: { width: 52, height: 52 },
  explainBox: {
    alignSelf: 'stretch',
    marginTop: 12,
    padding: 14,
    borderRadius: 14,
    backgroundColor: 'rgba(0,0,0,0.22)',
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.08)',
  },
  explainHead: { flexDirection: 'row', alignItems: 'center', gap: 6, marginBottom: 4 },
  explainLabel: { fontSize: 12, color: colors.gold, ...w.bold, letterSpacing: 0.3 },
  explainTitle: { fontSize: 16, color: colors.text, ...w.bold, lineHeight: 22 },
  explainText: { fontSize: 14, color: colors.text2, lineHeight: 21, marginTop: 2 },
  betterRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    marginTop: 8,
    padding: 10,
    borderRadius: 12,
    backgroundColor: 'rgba(255,255,255,0.06)',
  },
  betterWord: { fontSize: 16, color: colors.text, ...w.bold },
  betterMeaning: { fontSize: 13, color: colors.text2, lineHeight: 19, marginTop: 2 },
  betterMeta: { fontSize: 11, color: colors.muted, marginTop: 3 },
  reactionText: { flex: 1, fontSize: 13, lineHeight: 18, color: colors.text2, ...w.medium },
  wrongTitle: { fontSize: 16, ...w.bold, color: colors.danger, marginVertical: 8 },
  wrongRow: { flexDirection: 'row', alignItems: 'center', paddingVertical: 12, gap: 10 },
  wrongBorder: { borderTopWidth: 1, borderTopColor: colors.border },
  wrongWord: { fontSize: 18, ...w.bold, color: colors.text },
  wrongMeaning: { fontSize: 15, color: colors.text2, marginTop: 3, lineHeight: 21 },
});
