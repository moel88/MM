import { Ionicons } from '@expo/vector-icons';
import { useRouter } from 'expo-router';
import React, { useMemo, useState } from 'react';
import { FlatList, Image, Pressable, StyleSheet, View } from 'react-native';
import { img } from '../lib/character';
import { Button, Chip, Txt } from '../components/ui';
import { findWord, getBookMeta } from '../lib/books';
import { useStore } from '../lib/store';
import { colors, radius, shadow, w } from '../lib/theme';
import { speakWord } from '../lib/tts';
import { MODES, type Mode } from '../lib/types';

export default function WrongNote() {
  const { wrongIds, progress, dismissWrong } = useStore();
  const router = useRouter();
  const [mode, setMode] = useState<Mode>('see-choice');

  const items = useMemo(
    () =>
      wrongIds
        .map((id) => {
          const word = findWord(id);
          if (!word) return null;
          const bookTitle = getBookMeta(id.replace(/-\d+$/, ''))?.title ?? '';
          return { word, stat: progress.words[id], bookTitle };
        })
        .filter((x): x is NonNullable<typeof x> => !!x),
    [wrongIds, progress.words],
  );

  if (items.length === 0) {
    return (
      <View style={styles.center}>
        <Image source={img.stSmile} style={{ width: 140, height: 140 }} />
        <Txt style={styles.emptyTitle}>오답노트가 비어 있어요</Txt>
        <Txt style={styles.emptySub}>틀린 단어는 자동으로 여기에 모이고,{'\n'}연속 2번 맞히면 졸업합니다.</Txt>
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
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 12 }}>
            <Image source={img.stWriting} style={{ width: 64, height: 64 }} />
            <View style={{ flex: 1 }}>
              <Txt style={styles.headerTitle}>{items.length}개 단어 복습 대기</Txt>
              <Txt style={styles.headerSub}>연속 2번 맞히면 오답노트에서 졸업해요</Txt>
            </View>
          </View>
          <View style={[styles.modeRow, { marginTop: 14 }]}>
            {MODES.map((m) => (
              <Chip key={m.id} label={m.title} selected={mode === m.id} onPress={() => setMode(m.id)} />
            ))}
          </View>
          <Button
            title="오답 복습 시작"
            icon="play"
            onPress={() => router.push({ pathname: '/study', params: { wrong: '1', mode } })}
            style={{ marginTop: 14 }}
          />
        </View>
      }
      renderItem={({ item }) => (
        <View style={styles.row}>
          <Pressable onPress={() => speakWord(item.word.word)} style={styles.speaker} hitSlop={6}>
            <Ionicons name="volume-medium" size={20} color={colors.primary} />
          </Pressable>
          <View style={{ flex: 1 }}>
            <Txt style={styles.word}>{item.word.word}</Txt>
            <Txt style={styles.meaning}>{item.word.full ?? item.word.meaning}</Txt>
            <Txt style={styles.meta}>
              {item.bookTitle} · Day {item.word.day} · 틀림 {item.stat?.w ?? 0}회 · 연속정답 {item.stat?.streak ?? 0}
            </Txt>
          </View>
          <Pressable onPress={() => dismissWrong(item.word.id)} hitSlop={8} style={styles.dismiss}>
            <Txt scale={false} style={styles.dismissText}>
              졸업
            </Txt>
          </Pressable>
        </View>
      )}
    />
  );
}

const styles = StyleSheet.create({
  container: { padding: 16, paddingBottom: 32 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', padding: 24, gap: 8 },
  emptyIcon: {
    width: 72,
    height: 72,
    borderRadius: 24,
    backgroundColor: colors.successSoft,
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: 8,
  },
  emptyTitle: { fontSize: 20, ...w.bold, color: colors.text },
  emptySub: { color: colors.muted, textAlign: 'center', lineHeight: 21, fontSize: 14 },
  headerBox: { backgroundColor: colors.card, borderRadius: radius.lg, padding: 18, marginBottom: 12, ...shadow },
  headerTitle: { fontSize: 19, ...w.bold, color: colors.text },
  headerSub: { color: colors.muted, fontSize: 13, marginTop: 3 },
  modeRow: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: colors.card,
    borderRadius: radius.md,
    padding: 14,
    marginBottom: 8,
    gap: 12,
  },
  speaker: {
    width: 38,
    height: 38,
    borderRadius: 13,
    backgroundColor: colors.primarySoft,
    alignItems: 'center',
    justifyContent: 'center',
  },
  word: { fontSize: 18, ...w.bold, color: colors.text },
  meaning: { fontSize: 15, color: colors.text2, marginTop: 3, lineHeight: 21 },
  meta: { fontSize: 11, color: colors.muted, marginTop: 5 },
  dismiss: { paddingHorizontal: 11, paddingVertical: 7, borderRadius: 9, backgroundColor: colors.successSoft },
  dismissText: { color: colors.success, ...w.bold, fontSize: 12 },
});
