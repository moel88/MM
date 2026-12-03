import { Ionicons } from '@expo/vector-icons';
import React, { useMemo } from 'react';
import { Alert, ScrollView, StyleSheet, View } from 'react-native';
import { CoverImage } from '../components/Decor';
import { img } from '../lib/character';
import { Button, Card, ProgressBar, SectionTitle, Stat, Txt } from '../components/ui';
import { getBookMeta } from '../lib/books';
import { modeAccuracy, useStore } from '../lib/store';
import { colors, w } from '../lib/theme';
import { MASTER_STREAK, MODES, modeTitle } from '../lib/types';

export default function StatsScreen() {
  const { progress, resetAll } = useStore();

  const overall = useMemo(() => {
    const words = Object.values(progress.words);
    const total = progress.sessions.reduce((a, s) => a + s.total, 0);
    const correct = progress.sessions.reduce((a, s) => a + s.correct, 0);
    const mastered = words.filter((x) => x.streak >= MASTER_STREAK || (x.w === 0 && x.c > 0)).length;
    return { studied: words.length, mastered, sessions: progress.sessions.length, total, correct };
  }, [progress]);

  const week = useMemo(() => {
    const out: { label: string; count: number }[] = [];
    const now = new Date();
    for (let i = 6; i >= 0; i--) {
      const d = new Date(now);
      d.setDate(now.getDate() - i);
      const key = d.toDateString();
      const count = progress.sessions
        .filter((s) => new Date(s.at).toDateString() === key)
        .reduce((a, s) => a + s.total, 0);
      out.push({ label: ['일', '월', '화', '수', '목', '금', '토'][d.getDay()], count });
    }
    return out;
  }, [progress.sessions]);
  const weekMax = Math.max(1, ...week.map((x) => x.count));

  const recent = useMemo(() => progress.sessions.slice(-15).reverse(), [progress.sessions]);

  const confirmReset = () => {
    Alert.alert('학습 기록 초기화', '모든 학습 기록과 오답노트가 삭제됩니다. 계속할까요?', [
      { text: '취소', style: 'cancel' },
      { text: '초기화', style: 'destructive', onPress: () => void resetAll() },
    ]);
  };

  return (
    <ScrollView contentContainerStyle={styles.container}>
      <View style={bannerStyle.banner}>
        <CoverImage source={img.bgStars} aspect={1400 / 788} focusX={0.3} focusY={0.45} />
      </View>
      <Card>
        <View style={{ flexDirection: 'row' }}>
          <Stat label="학습한 단어" value={overall.studied} />
          <Stat label="완료한 단어" value={overall.mastered} color={colors.success} />
          <Stat label="학습 횟수" value={overall.sessions} />
          <Stat
            label="전체 정답률"
            value={overall.total ? `${Math.round((overall.correct / overall.total) * 100)}%` : '–'}
            color={colors.primary}
          />
        </View>
      </Card>

      <SectionTitle>최근 7일 학습량</SectionTitle>
      <Card>
        <View style={styles.weekRow}>
          {week.map((d, i) => {
            const h = Math.max(4, Math.round((d.count / weekMax) * 80));
            const today = i === week.length - 1;
            return (
              <View key={i} style={styles.weekCol}>
                <Txt scale={false} style={styles.weekCount}>
                  {d.count || ''}
                </Txt>
                <View
                  style={[
                    styles.weekBar,
                    { height: h, backgroundColor: d.count ? (today ? colors.primary : '#A5B4FC') : colors.border },
                  ]}
                />
                <Txt scale={false} style={[styles.weekLabel, today && { color: colors.primary, ...w.bold }]}>
                  {d.label}
                </Txt>
              </View>
            );
          })}
        </View>
      </Card>

      <SectionTitle>학습 방식별 정답률</SectionTitle>
      <Card style={{ gap: 16 }}>
        {MODES.map((m) => {
          const a = modeAccuracy(progress.sessions, m.id);
          const barColor = a.rate >= 80 ? colors.success : a.rate >= 50 ? colors.warning : colors.danger;
          return (
            <View key={m.id}>
              <View style={styles.modeRow}>
                <Txt style={styles.modeTitle}>{m.title}</Txt>
                <Txt style={styles.modeValue}>{a.total ? `${a.rate}%  (${a.correct}/${a.total})` : '기록 없음'}</Txt>
              </View>
              <ProgressBar value={a.total ? a.correct / a.total : 0} color={barColor} height={7} />
            </View>
          );
        })}
      </Card>

      <SectionTitle>최근 학습</SectionTitle>
      <Card style={{ paddingVertical: 6 }}>
        {recent.length === 0 && <Txt style={styles.empty}>아직 학습 기록이 없어요</Txt>}
        {recent.map((s, i) => {
          const title = s.bookId === 'wrong' ? '오답 복습' : (getBookMeta(s.bookId)?.title ?? s.bookId);
          const pct = s.total ? Math.round((s.correct / s.total) * 100) : 0;
          const d = new Date(s.at);
          const when = `${d.getMonth() + 1}/${d.getDate()} ${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
          const c = pct >= 80 ? colors.success : pct >= 50 ? colors.warning : colors.danger;
          return (
            <View key={`${s.at}-${i}`} style={[styles.sessionRow, i > 0 && styles.sessionBorder]}>
              <View style={[styles.sessionDot, { backgroundColor: c }]} />
              <View style={{ flex: 1 }}>
                <Txt style={styles.sessionTitle}>
                  {title}
                  {s.days.length > 0 && <Txt style={styles.sessionDays}> · Day {formatDays(s.days)}</Txt>}
                </Txt>
                <Txt style={styles.sessionMeta}>
                  {modeTitle(s.mode)} · {when}
                </Txt>
              </View>
              <View style={{ alignItems: 'flex-end' }}>
                <Txt style={[styles.sessionPct, { color: c }]}>{pct}%</Txt>
                <Txt style={styles.sessionCount}>
                  {s.correct}/{s.total}
                </Txt>
              </View>
            </View>
          );
        })}
      </Card>

      <Button
        title="학습 기록 초기화"
        icon="trash-outline"
        variant="ghost"
        onPress={confirmReset}
        style={{ marginTop: 22 }}
      />
      <View style={{ height: 24 }} />
      <View style={{ alignItems: 'center' }}>
        <Ionicons name="school" size={16} color={colors.border} />
      </View>
    </ScrollView>
  );
}

function formatDays(days: number[]) {
  if (days.length <= 3) return days.join(', ');
  return `${days[0]}~${days[days.length - 1]} (${days.length})`;
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  weekRow: { flexDirection: 'row', alignItems: 'flex-end', justifyContent: 'space-between', height: 120 },
  weekCol: { flex: 1, alignItems: 'center', justifyContent: 'flex-end', gap: 6 },
  weekCount: { fontSize: 11, color: colors.muted, ...w.semibold },
  weekBar: { width: 22, borderRadius: 7 },
  weekLabel: { fontSize: 12, color: colors.muted, ...w.medium },
  modeRow: { flexDirection: 'row', justifyContent: 'space-between', marginBottom: 7 },
  modeTitle: { ...w.semibold, color: colors.text, fontSize: 15 },
  modeValue: { color: colors.muted, fontSize: 13, ...w.semibold },
  empty: { color: colors.muted, textAlign: 'center', paddingVertical: 14 },
  sessionRow: { flexDirection: 'row', alignItems: 'center', paddingVertical: 12, gap: 12 },
  sessionBorder: { borderTopWidth: 1, borderTopColor: colors.border },
  sessionDot: { width: 10, height: 10, borderRadius: 5 },
  sessionTitle: { ...w.semibold, color: colors.text, fontSize: 15 },
  sessionDays: { color: colors.muted, ...w.regular },
  sessionMeta: { fontSize: 12, color: colors.muted, marginTop: 3 },
  sessionPct: { fontSize: 17, ...w.bold },
  sessionCount: { fontSize: 11, color: colors.muted, marginTop: 1 },
});

const bannerStyle = StyleSheet.create({
  banner: { height: 120, borderRadius: 22, overflow: 'hidden', marginBottom: 14, opacity: 0.95 },
});
