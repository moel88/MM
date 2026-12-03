import { Ionicons } from '@expo/vector-icons';
import React, { useEffect, useState } from 'react';
import { Linking, Platform, Pressable, ScrollView, StyleSheet, Switch, View } from 'react-native';
import { CoverImage } from '../components/Decor';
import { img } from '../lib/character';
import { Button, Card, Chip, Row, SectionTitle, Txt } from '../components/ui';
import { RATES, TEXT_SCALES, useSettings } from '../lib/settings';
import { colors, radius, w } from '../lib/theme';
import { getAutoVoiceId, loadEnglishVoices, pronounce, speakWithTts, type EnglishVoice } from '../lib/tts';

const SAMPLE = 'vocabulary';

export default function SettingsScreen() {
  const { settings, set } = useSettings();
  const [voices, setVoices] = useState<EnglishVoice[]>([]);
  const [loading, setLoading] = useState(true);
  const [lastSource, setLastSource] = useState<'online' | 'tts' | null>(null);

  useEffect(() => {
    loadEnglishVoices(true)
      .then(setVoices)
      .finally(() => setLoading(false));
  }, []);

  const autoId = getAutoVoiceId();
  const preview = (id: string | null) => speakWithTts(SAMPLE, settings.rate, id ?? autoId);

  const openTtsSettings = async () => {
    if (Platform.OS === 'android') {
      try {
        await Linking.sendIntent('com.android.settings.TTS_SETTINGS');
        return;
      } catch {}
    }
    Linking.openSettings().catch(() => {});
  };
  const installGoogleTts = async () => {
    const market = 'market://details?id=com.google.android.tts';
    const web = 'https://play.google.com/store/apps/details?id=com.google.android.tts';
    try {
      if (await Linking.canOpenURL(market)) return Linking.openURL(market);
    } catch {}
    Linking.openURL(web).catch(() => {});
  };

  return (
    <ScrollView contentContainerStyle={styles.container}>
      <View style={bannerStyle.banner}>
        <CoverImage source={img.bgStars} aspect={1400 / 788} focusX={0.3} focusY={0.45} />
      </View>
      <SectionTitle>발음</SectionTitle>
      <Card style={{ paddingVertical: 4 }}>
        <Row
          title="원어민 녹음 발음 사용"
          sub="인터넷에 연결돼 있으면 영어 사전의 실제 사람 발음을 먼저 재생하고, 없을 때만 기기 음성(TTS)을 씁니다."
          right={
            <Switch
              value={settings.onlineAudio}
              onValueChange={(v) => set('onlineAudio', v)}
              trackColor={{ true: colors.primary }}
            />
          }
        />
        <Row
          title="듣기 모드 자동 재생"
          sub="문제가 나오면 발음을 자동으로 들려줍니다."
          right={
            <Switch
              value={settings.autoSpeak}
              onValueChange={(v) => set('autoSpeak', v)}
              trackColor={{ true: colors.primary }}
            />
          }
        />
        <View style={styles.inlineRow}>
          <Txt style={styles.rowTitle}>발음 속도</Txt>
          <View style={{ flexDirection: 'row', gap: 8 }}>
            {RATES.map((r) => (
              <Chip
                key={r.value}
                label={r.label}
                selected={settings.rate === r.value}
                onPress={() => set('rate', r.value)}
              />
            ))}
          </View>
        </View>
        <View style={{ paddingVertical: 12 }}>
          <Button
            title="발음 테스트"
            icon="volume-high"
            variant="secondary"
            onPress={() => pronounce(SAMPLE).then(setLastSource)}
          />
          {lastSource && (
            <Txt style={styles.hint}>방금 재생: {lastSource === 'online' ? '원어민 녹음 발음' : '기기 음성(TTS)'}</Txt>
          )}
        </View>
      </Card>

      <SectionTitle>기기 음성(TTS) 선택</SectionTitle>
      <Card style={{ paddingVertical: 6 }}>
        <VoiceRow
          label="자동 선택 (추천)"
          sub={voices[0] ? `현재: ${voices[0].label}` : '기기에서 가장 품질 좋은 영어 음성을 고릅니다'}
          selected={settings.voiceId === null}
          onSelect={() => set('voiceId', null)}
          onPreview={() => preview(null)}
        />
        {loading && <Txt style={styles.hint}>음성 목록 불러오는 중…</Txt>}
        {!loading && voices.length === 0 && (
          <Txt style={styles.hint}>
            영어 음성을 찾지 못했습니다. 아래에서 Google 음성 인식 및 합성을 설치하고 영어 음성 데이터를 받아 주세요.
          </Txt>
        )}
        {voices.map((v, i) => (
          <VoiceRow
            key={v.identifier}
            label={v.label}
            sub={v.identifier}
            selected={settings.voiceId === v.identifier}
            onSelect={() => set('voiceId', v.identifier)}
            onPreview={() => preview(v.identifier)}
            last={i === voices.length - 1}
          />
        ))}
      </Card>

      <Card style={[styles.tipCard, { marginTop: 12 }]}>
        <View style={{ flexDirection: 'row', gap: 10, alignItems: 'center', marginBottom: 8 }}>
          <Ionicons name="sparkles" size={18} color={colors.accent} />
          <Txt style={[styles.rowTitle, { color: colors.text }]}>더 자연스러운 음성으로 바꾸기</Txt>
        </View>
        <Txt style={styles.tipText}>
          기기 음성이 어색하다면 Google 음성 엔진을 설치하고, 시스템 TTS 설정에서 기본 엔진을 Google로 바꾼 뒤 「음성
          데이터 설치 → 영어(미국)」에서 고품질 음성을 내려받으세요. 그다음 이 화면에서 “고음질” 음성을 고르면 됩니다.
        </Txt>
        <View style={{ flexDirection: 'row', gap: 8, marginTop: 12 }}>
          <Button
            small
            title="Google 음성 설치"
            icon="logo-google-playstore"
            onPress={installGoogleTts}
            style={{ flex: 1 }}
          />
          <Button
            small
            title="TTS 설정 열기"
            icon="settings-outline"
            variant="secondary"
            onPress={openTtsSettings}
            style={{ flex: 1 }}
          />
        </View>
      </Card>

      <SectionTitle>화면</SectionTitle>
      <Card>
        <Txt style={styles.rowTitle}>글자 크기</Txt>
        <View style={{ flexDirection: 'row', gap: 8, marginTop: 10 }}>
          {TEXT_SCALES.map((t) => (
            <Chip
              key={t.value}
              label={t.label}
              selected={settings.textScale === t.value}
              onPress={() => set('textScale', t.value)}
            />
          ))}
        </View>
        <View style={styles.previewBox}>
          <Txt style={styles.previewWord}>significant</Txt>
          <Txt style={styles.previewMeaning}>중요한; 의미 있는; 상당한, 아주 큰</Txt>
        </View>
      </Card>
      <View style={{ height: 32 }} />
    </ScrollView>
  );
}

function VoiceRow({
  label,
  sub,
  selected,
  onSelect,
  onPreview,
  last,
}: {
  label: string;
  sub?: string;
  selected: boolean;
  onSelect: () => void;
  onPreview: () => void;
  last?: boolean;
}) {
  return (
    <Pressable onPress={onSelect} style={[styles.voiceRow, !last && styles.voiceBorder]}>
      <Ionicons
        name={selected ? 'radio-button-on' : 'radio-button-off'}
        size={22}
        color={selected ? colors.primary : colors.muted}
      />
      <View style={{ flex: 1 }}>
        <Txt style={[styles.voiceLabel, selected && { color: colors.primary }]}>{label}</Txt>
        {sub ? (
          <Txt style={styles.voiceSub} numberOfLines={1}>
            {sub}
          </Txt>
        ) : null}
      </View>
      <Pressable onPress={onPreview} hitSlop={8} style={styles.playBtn}>
        <Ionicons name="play" size={16} color={colors.primary} />
      </Pressable>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  container: { padding: 16 },
  inlineRow: { paddingVertical: 14, borderTopWidth: 1, borderTopColor: colors.border, gap: 10 },
  rowTitle: { fontSize: 16, ...w.semibold, color: colors.text },
  hint: { fontSize: 13, color: colors.muted, marginTop: 10, lineHeight: 19 },
  voiceRow: { flexDirection: 'row', alignItems: 'center', gap: 12, paddingVertical: 12 },
  voiceBorder: { borderBottomWidth: 1, borderBottomColor: colors.border },
  voiceLabel: { fontSize: 15, ...w.semibold, color: colors.text },
  voiceSub: { fontSize: 12, color: colors.muted, marginTop: 2 },
  playBtn: {
    width: 34,
    height: 34,
    borderRadius: 17,
    backgroundColor: colors.primarySoft,
    alignItems: 'center',
    justifyContent: 'center',
  },
  tipCard: { backgroundColor: colors.warningSoft, borderWidth: 1, borderColor: '#5A4420' },
  tipText: { fontSize: 14, color: colors.text2, lineHeight: 21 },
  previewBox: { marginTop: 14, padding: 16, borderRadius: radius.md, backgroundColor: colors.bg, alignItems: 'center' },
  previewWord: { fontSize: 30, ...w.bold, color: colors.text },
  previewMeaning: { fontSize: 17, color: colors.text2, marginTop: 6, textAlign: 'center', lineHeight: 24 },
});

const bannerStyle = StyleSheet.create({
  banner: { height: 120, borderRadius: 22, overflow: 'hidden', marginBottom: 14, opacity: 0.95 },
});
