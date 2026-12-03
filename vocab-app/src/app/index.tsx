import { useRouter } from 'expo-router';
import React, { useMemo } from 'react';
import { Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { Card, ProgressBar, SectionTitle, Tag } from '../components/ui';
import { BOOK_LIST, getBook } from '../lib/books';
import { summarizeBook, useStore } from '../lib/store';
import { colors, levelColor, radius, shadow } from '../lib/theme';

const LEVELS = ['중등', '고등', '수능'];

export default function Home() {
  const { progress, wrongIds } = useStore();
  const router = useRouter();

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
    const studiedWords = Object.values(progress.words).filter((w) => w.last >= t).length;
    return { words, correct, studiedWords };
  }, [progress]);

  return (
    <ScrollView contentContainerStyle={styles.container}>
      <Card style={styles.hero}>
        <Text style={styles.heroTitle}>오늘의 학습</Text>
        <View style={styles.heroRow}>
          <HeroStat value={today.studiedWords} label="학습한 단어" />
          <HeroStat
            value={today.words ? `${Math.round((today.correct / today.words) * 100)}%` : '-'}
            label="오늘 정답률"
          />
          <HeroStat value={wrongIds.length} label="오답노트" />
        </View>
      </Card>

      <View style={styles.quickRow}>
        <Pressable style={[styles.quick, { backgroundColor: colors.dangerSoft }]} onPress={() => router.push('/wrong')}>
          <Text style={styles.quickIcon}>📕</Text>
          <Text style={styles.quickTitle}>오답노트</Text>
          <Text style={styles.quickSub}>
            {wrongIds.length > 0 ? `${wrongIds.length}개 복습 대기` : '틀린 단어 없음'}
          </Text>
        </Pressable>
        <Pressable
          style={[styles.quick, { backgroundColor: colors.successSoft }]}
          onPress={() => router.push('/stats')}
        >
          <Text style={styles.quickIcon}>📊</Text>
          <Text style={styles.quickTitle}>학습 통계</Text>
          <Text style={styles.quickSub}>{progress.sessions.length}회 학습</Text>
        </Pressable>
      </View>

      {LEVELS.map((level) => {
        const books = BOOK_LIST.filter((b) => b.level === level);
        if (books.length === 0) return null;
        return (
          <View key={level}>
            <SectionTitle>{level} 단어장</SectionTitle>
            {books.map((meta) => {
              const book = getBook(meta.id)!;
              const sum = summarizeBook(
                progress,
                meta.id,
                book.words.map((w) => w.id),
              );
              const ratio = meta.wordCount ? sum.mastered / meta.wordCount : 0;
              return (
                <Pressable
                  key={meta.id}
                  onPress={() => router.push({ pathname: '/book/[bookId]', params: { bookId: meta.id } })}
                  style={({ pressed }) => [styles.bookCard, pressed && { opacity: 0.9 }]}
                >
                  <View style={styles.bookHead}>
                    <View style={{ flex: 1 }}>
                      <Text style={styles.bookTitle}>{meta.title}</Text>
                      <Text style={styles.bookSub}>
                        {meta.wordCount.toLocaleString()}단어 · {meta.dayCount} Days
                      </Text>
                    </View>
                    <Tag label={level} color={levelColor[level] ?? colors.primary} />
                  </View>
                  <ProgressBar value={ratio} color={levelColor[level] ?? colors.primary} />
                  <View style={styles.bookFoot}>
                    <Text style={styles.bookFootText}>
                      완료 {sum.mastered}/{meta.wordCount} ({Math.round(ratio * 100)}%)
                    </Text>
                    {sum.wrong > 0 && (
                      <Text style={[styles.bookFootText, { color: colors.danger }]}>오답 {sum.wrong}</Text>
                    )}
                  </View>
                </Pressable>
              );
            })}
          </View>
        );
      })}
      <View style={{ height: 24 }} />
    </ScrollView>
  );
}

function HeroStat({ value, label }: { value: string | number; label: string }) {
  return (
    <View style={{ flex: 1, alignItems: 'center' }}>
      <Text style={styles.heroValue}>{value}</Text>
      <Text style={styles.heroLabel}>{label}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16, gap: 12 },
  hero: { backgroundColor: colors.primary },
  heroTitle: { color: '#C7D2FE', fontSize: 13, fontWeight: '700', marginBottom: 12 },
  heroRow: { flexDirection: 'row' },
  heroValue: { color: '#fff', fontSize: 26, fontWeight: '800' },
  heroLabel: { color: '#C7D2FE', fontSize: 12, marginTop: 2 },
  quickRow: { flexDirection: 'row', gap: 12 },
  quick: { flex: 1, borderRadius: radius.lg, padding: 14 },
  quickIcon: { fontSize: 22 },
  quickTitle: { fontSize: 16, fontWeight: '800', color: colors.text, marginTop: 6 },
  quickSub: { fontSize: 12, color: colors.muted, marginTop: 2 },
  bookCard: { backgroundColor: colors.card, borderRadius: radius.lg, padding: 16, marginBottom: 10, ...shadow },
  bookHead: { flexDirection: 'row', alignItems: 'flex-start', marginBottom: 12 },
  bookTitle: { fontSize: 18, fontWeight: '800', color: colors.text },
  bookSub: { fontSize: 13, color: colors.muted, marginTop: 2 },
  bookFoot: { flexDirection: 'row', justifyContent: 'space-between', marginTop: 8 },
  bookFootText: { fontSize: 12, color: colors.muted, fontWeight: '600' },
});
