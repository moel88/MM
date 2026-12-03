import { Ionicons } from '@expo/vector-icons';
import { Stack, useLocalSearchParams, useRouter } from 'expo-router';
import React, { useMemo, useState } from 'react';
import { Image, Pressable, ScrollView, StyleSheet, Switch, View } from 'react-native';
import { CoverImage } from '../../components/Decor';
import { LinearGradient } from 'expo-linear-gradient';
import { img, modeSticker } from '../../lib/character';
import { Button, Card, Chip, SectionTitle, Txt, type IconName } from '../../components/ui';
import { bookHasPlus, getBook, wordsForDays } from '../../lib/books';
import { useStore } from '../../lib/store';
import { colors, levelColor, levelSoft, radius, w } from '../../lib/theme';
import { MASTER_STREAK, MODES, type Mode } from '../../lib/types';

const LIMITS = [0, 10, 20, 30];
const MODE_ICON: Record<Mode, IconName> = {
  'see-choice': 'eye',
  'see-type': 'create',
  'hear-choice': 'headset',
  'hear-type': 'mic',
};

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

  const dayStatus = useMemo(() => {
    const map = new Map<number, { total: number; done: number; wrong: number }>();
    if (!book) return map;
    for (const x of book.words) {
      if (x.plus && !includePlus) continue;
      const cur = map.get(x.day) ?? { total: 0, done: 0, wrong: 0 };
      cur.total++;
      const s = progress.words[x.id];
      if (s && (s.streak >= MASTER_STREAK || (s.w === 0 && s.c > 0))) cur.done++;
      if (s && s.w > 0 && s.streak < MASTER_STREAK) cur.wrong++;
      map.set(x.day, cur);
    }
    return map;
  }, [book, progress.words, includePlus]);

  if (!book) {
    return (
      <View style={styles.center}>
        <Txt>단어장을 찾을 수 없습니다.</Txt>
      </View>
    );
  }

  const allDays = Array.from({ length: book.dayCount }, (_, i) => i + 1);
  const selectedWords = wordsForDays(book, days, includePlus);
  const count = limit && limit < selectedWords.length ? limit : selectedWords.length;
  const accent = levelColor[book.level] ?? colors.primary;
  const soft = levelSoft[book.level] ?? colors.primarySoft;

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
        <View style={styles.banner}>
          <CoverImage source={img.bgBook} aspect={1400 / 788} focusX={0.5} focusY={0.35} />
          <LinearGradient
            colors={['rgba(20,15,43,0.05)', 'rgba(20,15,43,0.85)']}
            start={{ x: 0, y: 0 }}
            end={{ x: 0, y: 1 }}
            style={StyleSheet.absoluteFill}
          />
          <View style={styles.bannerBottom}>
            <View style={[styles.headerIcon, { backgroundColor: soft }]}>
              <Ionicons name="library" size={22} color={accent} />
            </View>
            <View style={{ flex: 1 }}>
              <Txt style={styles.title}>{book.title}</Txt>
              <Txt style={styles.sub}>
                {book.wordCount.toLocaleString()}단어 · {book.dayCount} Days
              </Txt>
            </View>
          </View>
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
              const partial = st && st.total > 0 && !complete ? st.done / st.total : 0;
              return (
                <Pressable
                  key={d}
                  onPress={() => toggleDay(d)}
                  style={[
                    styles.dayCell,
                    selected && { backgroundColor: accent, borderColor: accent },
                    !selected && complete && { backgroundColor: colors.successSoft, borderColor: '#BBF0CB' },
                  ]}
                >
                  <Txt
                    scale={false}
                    style={[
                      styles.dayText,
                      selected && { color: colors.onPrimary },
                      !selected && complete && { color: colors.success },
                    ]}
                  >
                    {d}
                  </Txt>
                  {!selected && !complete && partial > 0 && (
                    <View style={styles.partialTrack}>
                      <View
                        style={[
                          styles.partialFill,
                          { width: `${Math.round(partial * 100)}%`, backgroundColor: accent },
                        ]}
                      />
                    </View>
                  )}
                  {st && st.wrong > 0 && !selected && <View style={styles.dot} />}
                </Pressable>
              );
            })}
          </View>
          {hasPlus && (
            <View style={styles.plusRow}>
              <View style={{ flex: 1 }}>
                <Txt style={styles.plusTitle}>+Plus 단어 포함</Txt>
                <Txt style={styles.plusSub}>Day별 추가 단어까지 함께 학습</Txt>
              </View>
              <Switch value={includePlus} onValueChange={setIncludePlus} trackColor={{ true: accent }} />
            </View>
          )}
          <View style={styles.legend}>
            <Txt style={styles.hint}>
              선택 {days.length} Days · {selectedWords.length}단어
            </Txt>
            <View style={{ flexDirection: 'row', gap: 10 }}>
              <LegendItem color={colors.success} label="완료" />
              <LegendItem color={colors.danger} label="오답 있음" round />
            </View>
          </View>
        </Card>

        <SectionTitle>학습 방식</SectionTitle>
        <View style={styles.modeGrid}>
          {MODES.map((m) => {
            const selected = m.id === mode;
            return (
              <Pressable
                key={m.id}
                onPress={() => setMode(m.id)}
                style={[styles.modeCard, selected && { borderColor: accent, backgroundColor: soft }]}
              >
                <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'flex-start' }}>
                  <View style={[styles.modeIcon, { backgroundColor: selected ? accent : colors.bg }]}>
                    <Ionicons name={MODE_ICON[m.id]} size={18} color={selected ? colors.onPrimary : colors.text2} />
                  </View>
                  <Image source={modeSticker[m.id]} style={styles.modeSticker} />
                </View>
                <Txt style={[styles.modeTitle, selected && { color: accent }]}>{m.title}</Txt>
                <Txt style={styles.modeDesc}>{m.desc}</Txt>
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
          icon="play"
          onPress={start}
          disabled={selectedWords.length === 0}
          color={accent}
          style={{ marginTop: 22 }}
        />
        <View style={{ height: 32 }} />
      </ScrollView>
    </>
  );
}

function LegendItem({ color, label, round }: { color: string; label: string; round?: boolean }) {
  return (
    <View style={{ flexDirection: 'row', alignItems: 'center', gap: 5 }}>
      <View style={{ width: 9, height: 9, borderRadius: round ? 5 : 2, backgroundColor: color }} />
      <Txt style={styles.hint}>{label}</Txt>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center' },
  banner: { height: 170, borderRadius: radius.xl, overflow: 'hidden', justifyContent: 'flex-end', marginBottom: 6 },
  bannerBottom: { flexDirection: 'row', alignItems: 'center', gap: 12, padding: 16 },
  modeSticker: { width: 44, height: 44, marginTop: -6, marginRight: -6 },
  headerIcon: { width: 44, height: 44, borderRadius: 14, alignItems: 'center', justifyContent: 'center' },
  title: { fontSize: 22, ...w.bold, color: '#fff', letterSpacing: -0.4 },
  sub: { color: colors.text2, marginTop: 2, fontSize: 13 },
  grid: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  dayCell: {
    width: 46,
    height: 46,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: colors.border,
    backgroundColor: colors.bg,
    alignItems: 'center',
    justifyContent: 'center',
  },
  dayText: { fontSize: 15, ...w.bold, color: colors.text },
  partialTrack: {
    position: 'absolute',
    bottom: 6,
    left: 10,
    right: 10,
    height: 3,
    borderRadius: 2,
    backgroundColor: colors.border,
  },
  partialFill: { height: 3, borderRadius: 2 },
  dot: { position: 'absolute', top: 6, right: 6, width: 7, height: 7, borderRadius: 4, backgroundColor: colors.danger },
  plusRow: {
    flexDirection: 'row',
    alignItems: 'center',
    marginTop: 16,
    paddingTop: 14,
    borderTopWidth: 1,
    borderTopColor: colors.border,
  },
  plusTitle: { ...w.semibold, color: colors.text, fontSize: 15 },
  plusSub: { fontSize: 12, color: colors.muted, marginTop: 2 },
  legend: { marginTop: 14, flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  hint: { fontSize: 12, color: colors.muted, ...w.medium },
  modeGrid: { flexDirection: 'row', flexWrap: 'wrap', gap: 10 },
  modeCard: {
    width: '48%',
    flexGrow: 1,
    backgroundColor: colors.card,
    borderRadius: radius.lg,
    padding: 16,
    borderWidth: 2,
    borderColor: colors.card,
  },
  modeIcon: { width: 36, height: 36, borderRadius: 12, alignItems: 'center', justifyContent: 'center' },
  modeTitle: { fontSize: 16, ...w.bold, color: colors.text, marginTop: 10 },
  modeDesc: { fontSize: 12, color: colors.muted, marginTop: 4, lineHeight: 17 },
});
