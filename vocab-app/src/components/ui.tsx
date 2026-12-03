import { Ionicons } from '@expo/vector-icons';
import React from 'react';
import {
  Pressable,
  StyleSheet,
  Text,
  View,
  type StyleProp,
  type TextProps,
  type TextStyle,
  type ViewStyle,
} from 'react-native';
import { useTextScale } from '../lib/settings';
import { colors, radius, shadow, w } from '../lib/theme';

export type IconName = React.ComponentProps<typeof Ionicons>['name'];

/**
 * 기본 텍스트: Pretendard 폰트 + 설정의 글자 크기 배율 적용.
 * fontSize/lineHeight는 style에서 읽어 배율을 곱한다.
 */
export function Txt({ style, scale = true, ...rest }: TextProps & { scale?: boolean }) {
  const s = useTextScale();
  const flat = { ...(StyleSheet.flatten([styles.text, style]) as TextStyle) };
  if (scale && s !== 1) {
    if (flat.fontSize) flat.fontSize = Math.round(flat.fontSize * s);
    if (flat.lineHeight) flat.lineHeight = Math.round(flat.lineHeight * s);
  }
  return <Text {...rest} style={flat} />;
}

export function Card({ children, style }: { children: React.ReactNode; style?: StyleProp<ViewStyle> }) {
  return <View style={[styles.card, style]}>{children}</View>;
}

type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger' | 'success';

export function Button({
  title,
  onPress,
  variant = 'primary',
  disabled,
  style,
  small,
  icon,
  color,
}: {
  title: string;
  onPress: () => void;
  variant?: ButtonVariant;
  disabled?: boolean;
  style?: StyleProp<ViewStyle>;
  small?: boolean;
  icon?: IconName;
  /** primary 색 덮어쓰기 */
  color?: string;
}) {
  const main = color ?? colors.primary;
  const bg =
    variant === 'primary'
      ? main
      : variant === 'danger'
        ? colors.danger
        : variant === 'success'
          ? colors.success
          : variant === 'secondary'
            ? colors.primarySoft
            : colors.card;
  const fg =
    variant === 'secondary'
      ? main
      : variant === 'ghost'
        ? colors.text2
        : variant === 'primary'
          ? colors.onPrimary
          : '#fff';
  return (
    <Pressable
      onPress={onPress}
      disabled={disabled}
      style={({ pressed }) => [
        styles.btn,
        small && styles.btnSmall,
        { backgroundColor: bg, opacity: disabled ? 0.45 : pressed ? 0.85 : 1 },
        variant === 'ghost' && { borderWidth: 1, borderColor: colors.border },
        variant === 'primary' && !disabled && { ...shadow, shadowColor: main, shadowOpacity: 0.3 },
        style,
      ]}
    >
      {icon && <Ionicons name={icon} size={small ? 16 : 20} color={fg} style={{ marginRight: 6 }} />}
      <Txt scale={false} style={[styles.btnText, small && { fontSize: 14 }, { color: fg }]}>
        {title}
      </Txt>
    </Pressable>
  );
}

export function Chip({
  label,
  selected,
  onPress,
  color = colors.primary,
  style,
}: {
  label: string;
  selected: boolean;
  onPress: () => void;
  color?: string;
  style?: StyleProp<ViewStyle>;
}) {
  return (
    <Pressable
      onPress={onPress}
      style={[
        styles.chip,
        selected ? { backgroundColor: color, borderColor: color } : { backgroundColor: colors.card },
        style,
      ]}
    >
      <Txt scale={false} style={[styles.chipText, selected && { color: colors.onPrimary, ...w.bold }]}>
        {label}
      </Txt>
    </Pressable>
  );
}

export function ProgressBar({
  value,
  color = colors.primary,
  height = 8,
  track = colors.border,
}: {
  value: number;
  color?: string;
  height?: number;
  track?: string;
}) {
  const pct = Math.max(0, Math.min(100, Math.round(value * 100)));
  return (
    <View style={[styles.track, { height, borderRadius: height / 2, backgroundColor: track }]}>
      <View style={{ width: `${pct}%`, height, borderRadius: height / 2, backgroundColor: color }} />
    </View>
  );
}

export function SectionTitle({ children, right }: { children: React.ReactNode; right?: React.ReactNode }) {
  return (
    <View style={styles.sectionRow}>
      <Txt style={styles.sectionTitle}>{children}</Txt>
      {right}
    </View>
  );
}

export function Tag({ label, color, bg }: { label: string; color: string; bg?: string }) {
  return (
    <View style={[styles.tag, { backgroundColor: bg ?? color + '1F' }]}>
      <Txt scale={false} style={[styles.tagText, { color }]}>
        {label}
      </Txt>
    </View>
  );
}

export function Stat({ label, value, color }: { label: string; value: string | number; color?: string }) {
  return (
    <View style={styles.stat}>
      <Txt style={[styles.statValue, color ? { color } : null]}>{value}</Txt>
      <Txt style={styles.statLabel}>{label}</Txt>
    </View>
  );
}

export function IconButton({
  name,
  onPress,
  color = colors.text2,
  size = 22,
  bg,
  style,
}: {
  name: IconName;
  onPress: () => void;
  color?: string;
  size?: number;
  bg?: string;
  style?: StyleProp<ViewStyle>;
}) {
  return (
    <Pressable
      onPress={onPress}
      hitSlop={8}
      style={({ pressed }) => [styles.iconBtn, bg ? { backgroundColor: bg } : null, pressed && { opacity: 0.6 }, style]}
    >
      <Ionicons name={name} size={size} color={color} />
    </Pressable>
  );
}

/** 설정 화면 등에 쓰는 행 */
export function Row({
  title,
  sub,
  right,
  onPress,
  last,
}: {
  title: string;
  sub?: string;
  right?: React.ReactNode;
  onPress?: () => void;
  last?: boolean;
}) {
  return (
    <Pressable onPress={onPress} disabled={!onPress} style={[styles.row, !last && styles.rowBorder]}>
      <View style={{ flex: 1 }}>
        <Txt style={styles.rowTitle}>{title}</Txt>
        {sub ? <Txt style={styles.rowSub}>{sub}</Txt> : null}
      </View>
      {right}
    </Pressable>
  );
}

const styles = StyleSheet.create({
  text: { ...w.regular, color: colors.text, fontSize: 15 },
  card: { backgroundColor: colors.card, borderRadius: radius.lg, padding: 18, ...shadow },
  btn: {
    flexDirection: 'row',
    paddingVertical: 16,
    paddingHorizontal: 20,
    borderRadius: radius.md,
    alignItems: 'center',
    justifyContent: 'center',
  },
  btnSmall: { paddingVertical: 9, paddingHorizontal: 14, borderRadius: radius.sm },
  btnText: { fontSize: 17, ...w.bold },
  chip: { paddingVertical: 9, paddingHorizontal: 15, borderRadius: 999, borderWidth: 1, borderColor: colors.border },
  chipText: { fontSize: 14, color: colors.text2, ...w.medium },
  track: { overflow: 'hidden', width: '100%' },
  sectionRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginBottom: 10,
    marginTop: 10,
  },
  sectionTitle: { fontSize: 18, ...w.bold, color: colors.text, letterSpacing: -0.3 },
  tag: { paddingHorizontal: 9, paddingVertical: 4, borderRadius: 8 },
  tagText: { fontSize: 12, ...w.bold },
  stat: { flex: 1, alignItems: 'center' },
  statValue: { fontSize: 24, ...w.bold, color: colors.text },
  statLabel: { fontSize: 12, color: colors.muted, marginTop: 3, ...w.medium },
  iconBtn: { width: 40, height: 40, borderRadius: 20, alignItems: 'center', justifyContent: 'center' },
  row: { flexDirection: 'row', alignItems: 'center', paddingVertical: 14, gap: 12 },
  rowBorder: { borderBottomWidth: 1, borderBottomColor: colors.border },
  rowTitle: { fontSize: 16, ...w.semibold, color: colors.text },
  rowSub: { fontSize: 13, color: colors.muted, marginTop: 3, lineHeight: 18 },
});
