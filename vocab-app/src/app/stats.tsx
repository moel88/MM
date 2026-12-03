import React, { useMemo } from 'react';
import { Alert, ScrollView, StyleSheet, Text, View } from 'react-native';
import { Button, Card, ProgressBar, SectionTitle, Stat } from '../components/ui';
import { getBookMeta } from '../lib/books';
import { modeAccuracy, useStore } from '../lib/store';
import { colors } from '../lib/theme';
import { MASTER_STREAK, MODES, modeTitle } from '../lib/types';

export default function StatsScreen() {
  const { progress, resetAll } = useStore();

  const overall = useMemo(() => {
    const words = Object.values(progress.words);
    const total = progress.sessions.reduce((a, s) => a + s.total, 0);
    const correct = progress.sessions.reduce((a, s) => a + s.correct, 0);
    const mastered = words.filter((w) => w.streak >= MASTER_STREAK || (w.w === 0 && w.c > 0)).length;
    return { studied: words.length, mastered, sessions: progress.sessions.length, total, correct };
  }, [progress]);

  const recent = useMemo(() => progress.sessions.slice(-15).reverse(), [progress.sessions]);

  const confirmReset = () => {
    Alert.alert('학습 기록 초기화', '모든 학습 기록과 오답노트가 삭제됩니다. 계속할까요?', [
      { text: '취소', style: 'cancel' },
      { text: '초기화', style: 'destructive', onPress: () => void resetAll() },
    ]);
  };

  return (
    <ScrollView contentContainerStyle={styles.container}>
      <Card>
        <View style={{ flexDirection: 'row' }}>
          <Stat label="학습한 단어" value={overall.studied} />
          <Stat label="완료한 단어" value={overall.mastered} color={colors.success} />
          <Stat label="학습 횟수" value={overall.sessions} />
          <Stat
            label="전체 정답률"
            value={overall.total ? `${Math.round((overall.correct / overall.total) * 100)}%` : '-'}
            color={colors.primary}
          />
        </View>
      </Card>

      <SectionTitle>학습 방식별 정답률</SectionTitle>
      <Card style={{ gap: 14 }}>
        {MODES.map((m) => {
          const a = modeAccuracy(progress.sessions, m.id);
          return (
            <View key={m.id}>
              <View style={styles.modeRow}>
                <Text style={styles.modeTitle}>
                  {m.icon} {m.title}
                </Text>
                <Text style={styles.modeValue}>{a.total ? `${a.rate}%  (${a.correct}/${a.total})` : '기록 없음'}</Text>
              </View>
              <ProgressBar
                value={a.total ? a.correct / a.total : 0}
                color={a.rate >= 80 ? colors.success : a.rate >= 50 ? colors.warning : colors.danger}
                height={6}
              />
            </View>
          );
        })}
      </Card>

      <SectionTitle>최근 학습</SectionTitle>
      <Card>
        {recent.length === 0 && <Text style={styles.empty}>아직 학습 기록이 없어요</Text>}
        {recent.map((s, i) => {
          const title = s.bookId === 'wrong' ? '오답 복습' : (getBookMeta(s.bookId)?.title ?? s.bookId);
          const pct = s.total ? Math.round((s.correct / s.total) * 100) : 0;
          const d = new Date(s.at);
          const when = `${d.getMonth() + 1}/${d.getDate()} ${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
          return (
            <View key={`${s.at}-${i}`} style={[styles.sessionRow, i > 0 && styles.sessionBorder]}>
              <View style={{ flex: 1 }}>
                <Text style={styles.sessionTitle}>
                  {title}
                  {s.days.length > 0 && <Text style={styles.sessionDays}> · Day {formatDays(s.days)}</Text>}
                </Text>
                <Text style={styles.sessionMeta}>
                  {modeTitle(s.mode)} · {when}
                </Text>
              </View>
              <Text
                style={[
                  styles.sessionPct,
                  { color: pct >= 80 ? colors.success : pct >= 50 ? colors.warning : colors.danger },
                ]}
              >
                {pct}%
              </Text>
              <Text style={styles.sessionCount}>
                {s.correct}/{s.total}
              </Text>
            </View>
          );
        })}
      </Card>

      <Button title="학습 기록 초기화" variant="ghost" onPress={confirmReset} style={{ marginTop: 20 }} />
      <View style={{ height: 24 }} />
    </ScrollView>
  );
}

function formatDays(days: number[]) {
  if (days.length <= 3) return days.join(', ');
  return `${days[0]}~${days[days.length - 1]} (${days.length})`;
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  modeRow: { flexDirection: 'row', justifyContent: 'space-between', marginBottom: 6 },
  modeTitle: { fontWeight: '700', color: colors.text },
  modeValue: { color: colors.muted, fontSize: 13, fontWeight: '600' },
  empty: { color: colors.muted, textAlign: 'center', paddingVertical: 12 },
  sessionRow: { flexDirection: 'row', alignItems: 'center', paddingVertical: 10, gap: 10 },
  sessionBorder: { borderTopWidth: 1, borderTopColor: colors.border },
  sessionTitle: { fontWeight: '700', color: colors.text },
  sessionDays: { color: colors.muted, fontWeight: '500' },
  sessionMeta: { fontSize: 12, color: colors.muted, marginTop: 2 },
  sessionPct: { fontSize: 16, fontWeight: '800' },
  sessionCount: { fontSize: 12, color: colors.muted, width: 44, textAlign: 'right' },
});
