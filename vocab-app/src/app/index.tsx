import { Ionicons, MaterialCommunityIcons } from '@expo/vector-icons';
import { LinearGradient } from 'expo-linear-gradient';
import { useRouter } from 'expo-router';
import React, { useMemo } from 'react';
import { Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { Butterflies, CoverImage } from '../components/Decor';
import { IconButton, ProgressBar, SectionTitle, Tag, Txt } from '../components/ui';
import { BOOK_LIST, getBook } from '../lib/books';
import { character, homeLine, img } from '../lib/character';
import { summarizeBook, useStore } from '../lib/store';
import { colors, levelColor, levelSoft, radius, shadow, shadowLg, w } from '../lib/theme';

const LEVELS = ['중등', '고등', '수능'];

export default function Home() {
  const { progress, wrongIds } = useStore();
  const router = useRouter();
  const insets = useSafeAreaInsets();

  const today = useMemo(() => {
    const start = new Date();
    start.setHours(0, 0, 0, 0);
    const t = start.getTime();
    let words = 0;
    let correct = 0;
    for (const s of progress.sessions) {
      if (s.at >= t) {
        words += s.total;
        correct += s.correct;
      }
    }
    const studiedWords = Object.values(progress.words).filter((x) => x.last >= t).length;
    return { words, correct, studiedWords };
  }, [progress]);

  const streak = useMemo(() => countStreak(progress.sessions.map((s) => s.at)), [progress.sessions]);
  const line = useMemo(() => homeLine(), []);

  return (
    <View style={{ flex: 1 }}>
      <Butterflies />
      <ScrollView contentContainerStyle={[styles.container, { paddingTop: insets.top + 12 }]}>
        <View style={styles.topBar}>
          <View>
            <Txt style={styles.greeting}>with {character.name}</Txt>
            <Txt style={styles.appTitle}>단어마스터</Txt>
          </View>
          <IconButton
            name="settings-outline"
            onPress={() => router.push('/settings')}
            bg={colors.card}
            style={shadow}
          />
        </View>

        {/* 캐릭터 히어로: A01 배경, 인물은 왼쪽 → 글은 오른쪽 스크림 위에 */}
        <View style={styles.hero}>
          <CoverImage source={img.bgHome} aspect={1400 / 788} focusX={0.3} focusY={0.32} />
          <LinearGradient
            colors={['rgba(20,15,43,0)', 'rgba(20,15,43,0.55)', 'rgba(20,15,43,0.92)']}
            locations={[0.25, 0.5, 1]}
            start={{ x: 0, y: 0.3 }}
            end={{ x: 1, y: 0.7 }}
            style={StyleSheet.absoluteFill}
          />
          <LinearGradient
            colors={['rgba(20,15,43,0)', 'rgba(20,15,43,0.75)']}
            start={{ x: 0, y: 0.45 }}
            end={{ x: 0, y: 1 }}
            style={StyleSheet.absoluteFill}
          />
          <View style={styles.heroRight}>
            <View style={styles.bubble}>
              <Txt style={styles.bubbleText}>{line}</Txt>
            </View>
          </View>
          <View style={styles.heroBottom}>
            <HeroStat value={today.studiedWords} label="오늘 학습" />
            <HeroStat
              value={today.words ? `${Math.round((today.correct / today.words) * 100)}%` : '–'}
              label="정답률"
            />
            <HeroStat value={wrongIds.length} label="오답" />
            {streak > 0 && (
              <View style={styles.streak}>
                <Ionicons name="flame" size={13} color={colors.gold} />
                <Txt scale={false} style={styles.streakText}>
                  {streak}일 연속
                </Txt>
              </View>
            )}
          </View>
        </View>

        <View style={styles.quickRow}>
          <QuickCard
            icon="book"
            color={colors.danger}
            bg={colors.dangerSoft}
            title="오답노트"
            sub={wrongIds.length > 0 ? `${wrongIds.length}개 복습 대기` : '틀린 단어 없음'}
            onPress={() => router.push('/wrong')}
          />
          <QuickCard
            icon="stats-chart"
            color={colors.success}
            bg={colors.successSoft}
            title="학습 통계"
            sub={`${progress.sessions.length}회 학습`}
            onPress={() => router.push('/stats')}
          />
        </View>

        {LEVELS.map((level) => {
          const books = BOOK_LIST.filter((b) => b.level === level);
          if (books.length === 0) return null;
          const accent = levelColor[level] ?? colors.primary;
          return (
            <View key={level}>
              <SectionTitle right={<MaterialCommunityIcons name="butterfly-outline" size={16} color={colors.muted} />}>
                {level} 단어장
              </SectionTitle>
              {books.map((meta) => {
                const book = getBook(meta.id)!;
                const sum = summarizeBook(
                  progress,
                  meta.id,
                  book.words.map((x) => x.id),
                );
                const ratio = meta.wordCount ? sum.mastered / meta.wordCount : 0;
                return (
                  <Pressable
                    key={meta.id}
                    onPress={() => router.push({ pathname: '/book/[bookId]', params: { bookId: meta.id } })}
                    style={({ pressed }) => [
                      styles.bookCard,
                      pressed && { transform: [{ scale: 0.985 }], opacity: 0.95 },
                    ]}
                  >
                    <View style={[styles.bookIcon, { backgroundColor: levelSoft[level] ?? colors.primarySoft }]}>
                      <Ionicons name="library" size={22} color={accent} />
                    </View>
                    <View style={{ flex: 1 }}>
                      <View style={styles.bookHead}>
                        <Txt style={styles.bookTitle}>{meta.title}</Txt>
                        <Tag label={level} color={accent} bg={levelSoft[level]} />
                      </View>
                      <Txt style={styles.bookSub}>
                        {meta.wordCount.toLocaleString()}단어 · {meta.dayCount} Days
                      </Txt>
                      <View style={{ marginTop: 10 }}>
                        <ProgressBar value={ratio} color={accent} height={7} track={colors.border} />
                      </View>
                      <View style={styles.bookFoot}>
                        <Txt style={styles.bookFootText}>
                          완료 {sum.mastered.toLocaleString()} / {meta.wordCount.toLocaleString()} ·{' '}
                          {Math.round(ratio * 100)}%
                        </Txt>
                        {sum.wrong > 0 && (
                          <Txt style={[styles.bookFootText, { color: colors.danger }]}>오답 {sum.wrong}</Txt>
                        )}
                      </View>
                    </View>
                    <Ionicons name="chevron-forward" size={18} color={colors.muted} />
                  </Pressable>
                );
              })}
            </View>
          );
        })}
        <View style={{ height: 32 }} />
      </ScrollView>
    </View>
  );
}

/** 오늘(또는 어제)부터 거꾸로 연속으로 학습한 날 수 */
function countStreak(times: number[]) {
  if (times.length === 0) return 0;
  const days = new Set(times.map((t) => new Date(t).toDateString()));
  let streak = 0;
  const d = new Date();
  if (!days.has(d.toDateString())) d.setDate(d.getDate() - 1);
  while (days.has(d.toDateString())) {
    streak++;
    d.setDate(d.getDate() - 1);
  }
  return streak;
}

function HeroStat({ value, label }: { value: string | number; label: string }) {
  return (
    <View style={{ alignItems: 'flex-start' }}>
      <Txt scale={false} style={styles.heroValue}>
        {value}
      </Txt>
      <Txt scale={false} style={styles.heroLabel}>
        {label}
      </Txt>
    </View>
  );
}

function QuickCard({
  icon,
  color,
  bg,
  title,
  sub,
  onPress,
}: {
  icon: React.ComponentProps<typeof Ionicons>['name'];
  color: string;
  bg: string;
  title: string;
  sub: string;
  onPress: () => void;
}) {
  return (
    <Pressable onPress={onPress} style={({ pressed }) => [styles.quick, pressed && { opacity: 0.9 }]}>
      <View style={[styles.quickIcon, { backgroundColor: bg }]}>
        <Ionicons name={icon} size={20} color={color} />
      </View>
      <Txt style={styles.quickTitle}>{title}</Txt>
      <Txt style={styles.quickSub}>{sub}</Txt>
    </Pressable>
  );
}

const HERO_H = 236;

const styles = StyleSheet.create({
  container: { padding: 16, gap: 12 },
  topBar: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', marginBottom: 2 },
  greeting: { fontSize: 13, color: colors.accent, ...w.semibold, letterSpacing: 0.3 },
  appTitle: { fontSize: 28, ...w.bold, color: colors.text, letterSpacing: -0.5, marginTop: 2 },
  hero: {
    borderRadius: radius.xl,
    height: HERO_H,
    overflow: 'hidden',
    borderWidth: 1,
    borderColor: '#4B3C86',
    justifyContent: 'space-between',
    ...shadowLg,
  },
  heroRight: { alignItems: 'flex-end', padding: 14 },
  bubble: {
    maxWidth: '58%',
    backgroundColor: 'rgba(20,15,43,0.55)',
    borderRadius: 16,
    borderTopRightRadius: 4,
    padding: 12,
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.18)',
  },
  bubbleText: { fontSize: 14, lineHeight: 21, color: colors.text, ...w.medium },
  heroBottom: { flexDirection: 'row', alignItems: 'flex-end', paddingHorizontal: 18, paddingBottom: 14, gap: 18 },
  heroValue: { color: '#fff', fontSize: 22, ...w.bold },
  heroLabel: { color: colors.text2, fontSize: 11, marginTop: 1, ...w.medium },
  streak: {
    marginLeft: 'auto',
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    backgroundColor: 'rgba(242,207,138,0.15)',
    paddingHorizontal: 9,
    paddingVertical: 5,
    borderRadius: 999,
  },
  streakText: { color: colors.gold, fontSize: 12, ...w.bold },
  quickRow: { flexDirection: 'row', gap: 12 },
  quick: { flex: 1, borderRadius: radius.lg, padding: 16, backgroundColor: colors.card, ...shadow },
  quickIcon: { width: 40, height: 40, borderRadius: 14, alignItems: 'center', justifyContent: 'center' },
  quickTitle: { fontSize: 16, ...w.bold, color: colors.text, marginTop: 12 },
  quickSub: { fontSize: 13, color: colors.muted, marginTop: 2 },
  bookCard: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 14,
    backgroundColor: colors.card,
    borderRadius: radius.lg,
    padding: 16,
    marginBottom: 10,
    ...shadow,
  },
  bookIcon: { width: 48, height: 48, borderRadius: 16, alignItems: 'center', justifyContent: 'center' },
  bookHead: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 8 },
  bookTitle: { fontSize: 18, ...w.bold, color: colors.text, letterSpacing: -0.3 },
  bookSub: { fontSize: 13, color: colors.muted, marginTop: 3 },
  bookFoot: { flexDirection: 'row', justifyContent: 'space-between', marginTop: 8 },
  bookFootText: { fontSize: 12, color: colors.text2, ...w.medium },
});
