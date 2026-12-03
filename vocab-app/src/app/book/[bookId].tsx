import { Stack, useLocalSearchParams, useRouter } from 'expo-router';
import React, { useMemo, useState } from 'react';
import { Pressable, ScrollView, StyleSheet, Switch, Text, View } from 'react-native';
import { Button, Card, Chip, SectionTitle } from '../../components/ui';
import { bookHasPlus, getBook, wordsForDays } from '../../lib/books';
import { useStore } from '../../lib/store';
import { colors, levelColor, radius } from '../../lib/theme';
import { MASTER_STREAK, MODES, type Mode } from '../../lib/types';

const LIMITS = [0, 10, 20, 30];

export default function BookScreen() {
  const { bookId } = useLocalSearchParams<{ bookId: string }>();
  const router = useRouter();
  const { progress } = useStore();
  const book = getBook(bookId);

  const [days, setDays] = useState<number[]>([1]);
  const [mode, setMode] = useState<Mode>('see-choice');
  const [includePlus, setIncludePlus] = useState(false);
  const [limit, setLimit] = useState(0);

  const hasPlus = useMemo(() => (book ? bookHasPlus(book) : false), [book]);

  // Day별 완료율 (칩 색상용)
  const dayStatus = useMemo(() => {
    const map = new Map<number, { total: number; done: number; wrong: number }>();
    if (!book) return map;
    for (const w of book.words) {
      if (w.plus && !includePlus) continue;
      const cur = map.get(w.day) ?? { total: 0, done: 0, wrong: 0 };
      cur.total++;
      const s = progress.words[w.id];
      if (s && (s.streak >= MASTER_STREAK || (s.w === 0 && s.c > 0))) cur.done++;
      if (s && s.w > 0 && s.streak < MASTER_STREAK) cur.wrong++;
      map.set(w.day, cur);
    }
    return map;
  }, [book, progress.words, includePlus]);

  if (!book) {
    return (
      <View style={styles.center}>
        <Text>단어장을 찾을 수 없습니다.</Text>
      </View>
    );
  }

  const allDays = Array.from({ length: book.dayCount }, (_, i) => i + 1);
  const selectedWords = wordsForDays(book, days, includePlus);
  const count = limit && limit < selectedWords.length ? limit : selectedWords.length;
  const accent = levelColor[book.level] ?? colors.primary;

  const toggleDay = (d: number) =>
    setDays((prev) => (prev.includes(d) ? prev.filter((x) => x !== d) : [...prev, d].sort((a, b) => a - b)));

  const start = () => {
    router.push({
      pathname: '/study',
      params: { bookId: book.id, days: days.join(','), mode, plus: includePlus ? '1' : '0', limit: String(limit) },
    });
  };

  return (
    <>
      <Stack.Screen options={{ title: book.title }} />
      <ScrollView contentContainerStyle={styles.container}>
        <View style={styles.header}>
          <Text style={styles.title}>{book.title}</Text>
          <Text style={styles.sub}>
            {book.wordCount.toLocaleString()}단어 · {book.dayCount} Days
          </Text>
        </View>

        <SectionTitle
          right={
            <View style={{ flexDirection: 'row', gap: 8 }}>
              <Button small variant="ghost" title="전체" onPress={() => setDays(allDays)} />
              <Button small variant="ghost" title="해제" onPress={() => setDays([])} />
            </View>
          }
        >
          Day 선택
        </SectionTitle>
        <Card>
          <View style={styles.grid}>
            {allDays.map((d) => {
              const st = dayStatus.get(d);
              const selected = days.includes(d);
              const complete = st && st.total > 0 && st.done === st.total;
              return (
                <Pressable
                  key={d}
                  onPress={() => toggleDay(d)}
                  style={[
                    styles.dayCell,
                    selected && { backgroundColor: accent, borderColor: accent },
                    !selected && complete && { backgroundColor: colors.successSoft, borderColor: colors.success },
                  ]}
                >
                  <Text
                    style={[
                      styles.dayText,
                      selected && { color: '#fff' },
                      !selected && complete && { color: colors.success },
                    ]}
                  >
                    {d}
                  </Text>
                  {st && st.wrong > 0 && !selected && <View style={styles.dot} />}
                </Pressable>
              );
            })}
          </View>
          {hasPlus && (
            <View style={styles.plusRow}>
              <View style={{ flex: 1 }}>
                <Text style={styles.plusTitle}>+Plus 단어 포함</Text>
                <Text style={styles.plusSub}>Day별 추가 단어까지 함께 학습</Text>
              </View>
              <Switch value={includePlus} onValueChange={setIncludePlus} trackColor={{ true: accent }} />
            </View>
          )}
          <Text style={styles.hint}>
            선택 {days.length} Days · {selectedWords.length}단어
            {'  '}
            <Text style={{ color: colors.success }}>■ 완료</Text>{' '}
            <Text style={{ color: colors.danger }}>● 오답 있음</Text>
          </Text>
        </Card>

        <SectionTitle>학습 방식</SectionTitle>
        <View style={styles.modeGrid}>
          {MODES.map((m) => {
            const selected = m.id === mode;
            return (
              <Pressable
                key={m.id}
                onPress={() => setMode(m.id)}
                style={[styles.modeCard, selected && { borderColor: accent, backgroundColor: colors.primarySoft }]}
              >
                <Text style={styles.modeIcon}>{m.icon}</Text>
                <Text style={[styles.modeTitle, selected && { color: accent }]}>{m.title}</Text>
                <Text style={styles.modeDesc}>{m.desc}</Text>
              </Pressable>
            );
          })}
        </View>

        <SectionTitle>문제 수</SectionTitle>
        <View style={{ flexDirection: 'row', gap: 8 }}>
          {LIMITS.map((l) => (
            <Chip
              key={l}
              label={l === 0 ? '전체' : `${l}개`}
              selected={limit === l}
              onPress={() => setLimit(l)}
              color={accent}
            />
          ))}
        </View>

        <Button
          title={selectedWords.length ? `${count}단어 학습 시작` : 'Day를 선택하세요'}
          onPress={start}
          disabled={selectedWords.length === 0}
          style={{ marginTop: 20, backgroundColor: accent }}
        />
        <View style={{ height: 32 }} />
      </ScrollView>
    </>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center' },
  header: { marginBottom: 8 },
  title: { fontSize: 24, fontWeight: '800', color: colors.text },
  sub: { color: colors.muted, marginTop: 4 },
  grid: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  dayCell: {
    width: 44,
    height: 44,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: colors.border,
    alignItems: 'center',
    justifyContent: 'center',
  },
  dayText: { fontSize: 15, fontWeight: '700', color: colors.text },
  dot: { position: 'absolute', top: 5, right: 5, width: 7, height: 7, borderRadius: 4, backgroundColor: colors.danger },
  plusRow: {
    flexDirection: 'row',
    alignItems: 'center',
    marginTop: 14,
    paddingTop: 12,
    borderTopWidth: 1,
    borderTopColor: colors.border,
  },
  plusTitle: { fontWeight: '700', color: colors.text },
  plusSub: { fontSize: 12, color: colors.muted },
  hint: { marginTop: 12, fontSize: 12, color: colors.muted },
  modeGrid: { flexDirection: 'row', flexWrap: 'wrap', gap: 10 },
  modeCard: {
    width: '48%',
    flexGrow: 1,
    backgroundColor: colors.card,
    borderRadius: radius.lg,
    padding: 14,
    borderWidth: 2,
    borderColor: 'transparent',
  },
  modeIcon: { fontSize: 22 },
  modeTitle: { fontSize: 16, fontWeight: '800', color: colors.text, marginTop: 8 },
  modeDesc: { fontSize: 12, color: colors.muted, marginTop: 4, lineHeight: 17 },
});
