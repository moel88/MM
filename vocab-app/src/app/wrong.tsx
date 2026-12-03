import { useRouter } from 'expo-router';
import React, { useMemo, useState } from 'react';
import { FlatList, Pressable, StyleSheet, Text, View } from 'react-native';
import { Button, Chip } from '../components/ui';
import { findWord, getBookMeta } from '../lib/books';
import { useStore } from '../lib/store';
import { colors, radius, shadow } from '../lib/theme';
import { MODES, type Mode } from '../lib/types';
import { speakWord } from '../lib/tts';

export default function WrongNote() {
  const { wrongIds, progress, dismissWrong } = useStore();
  const router = useRouter();
  const [mode, setMode] = useState<Mode>('see-choice');

  const items = useMemo(
    () =>
      wrongIds
        .map((id) => {
          const w = findWord(id);
          if (!w) return null;
          const bookTitle = getBookMeta(id.replace(/-\d+$/, ''))?.title ?? '';
          return { word: w, stat: progress.words[id], bookTitle };
        })
        .filter((x): x is NonNullable<typeof x> => !!x),
    [wrongIds, progress.words],
  );

  if (items.length === 0) {
    return (
      <View style={styles.center}>
        <Text style={{ fontSize: 44 }}>🎉</Text>
        <Text style={styles.emptyTitle}>오답노트가 비어 있어요</Text>
        <Text style={styles.emptySub}>틀린 단어는 자동으로 여기에 모이고,{'\n'}연속 2번 맞히면 졸업합니다.</Text>
      </View>
    );
  }

  return (
    <FlatList
      data={items}
      keyExtractor={(it) => it.word.id}
      contentContainerStyle={styles.container}
      ListHeaderComponent={
        <View style={styles.headerBox}>
          <Text style={styles.headerTitle}>{items.length}개 단어 복습 대기</Text>
          <Text style={styles.headerSub}>연속 2번 맞히면 오답노트에서 졸업해요</Text>
          <View style={styles.modeRow}>
            {MODES.map((m) => (
              <Chip key={m.id} label={`${m.icon} ${m.title}`} selected={mode === m.id} onPress={() => setMode(m.id)} />
            ))}
          </View>
          <Button
            title="오답 복습 시작"
            onPress={() => router.push({ pathname: '/study', params: { wrong: '1', mode } })}
            style={{ marginTop: 12 }}
          />
        </View>
      }
      renderItem={({ item }) => (
        <View style={styles.row}>
          <Pressable onPress={() => speakWord(item.word.word)} style={{ flex: 1 }}>
            <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
              <Text style={styles.word}>{item.word.word}</Text>
              <Text style={styles.speaker}>🔊</Text>
            </View>
            <Text style={styles.meaning}>{item.word.full ?? item.word.meaning}</Text>
            <Text style={styles.meta}>
              {item.bookTitle} · Day {item.word.day} · 틀림 {item.stat?.w ?? 0}회 · 연속정답 {item.stat?.streak ?? 0}
            </Text>
          </Pressable>
          <Pressable onPress={() => dismissWrong(item.word.id)} hitSlop={8} style={styles.dismiss}>
            <Text style={styles.dismissText}>졸업</Text>
          </Pressable>
        </View>
      )}
    />
  );
}

const styles = StyleSheet.create({
  container: { padding: 16, paddingBottom: 32 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', padding: 24, gap: 8 },
  emptyTitle: { fontSize: 20, fontWeight: '800', color: colors.text },
  emptySub: { color: colors.muted, textAlign: 'center', lineHeight: 20 },
  headerBox: { backgroundColor: colors.card, borderRadius: radius.lg, padding: 16, marginBottom: 12, ...shadow },
  headerTitle: { fontSize: 18, fontWeight: '800', color: colors.text },
  headerSub: { color: colors.muted, fontSize: 13, marginTop: 2, marginBottom: 12 },
  modeRow: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: colors.card,
    borderRadius: radius.md,
    padding: 14,
    marginBottom: 8,
    gap: 10,
  },
  word: { fontSize: 18, fontWeight: '800', color: colors.text },
  speaker: { fontSize: 14 },
  meaning: { fontSize: 14, color: colors.text, marginTop: 3 },
  meta: { fontSize: 11, color: colors.muted, marginTop: 4 },
  dismiss: { paddingHorizontal: 10, paddingVertical: 6, borderRadius: 8, backgroundColor: colors.successSoft },
  dismissText: { color: colors.success, fontWeight: '800', fontSize: 12 },
});
