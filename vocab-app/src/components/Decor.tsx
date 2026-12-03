import { MaterialCommunityIcons } from '@expo/vector-icons';
import React, { useState } from 'react';
import { Image, StyleSheet, View, type ImageSourcePropType, type StyleProp, type ViewStyle } from 'react-native';
import { colors } from '../lib/theme';

type Fly = { x: number; y: number; size: number; rot: number; op: number; color?: string };

const DEFAULT: Fly[] = [
  { x: 0.06, y: 0.12, size: 18, rot: -20, op: 0.55 },
  { x: 0.2, y: 0.72, size: 12, rot: 15, op: 0.35 },
  { x: 0.55, y: 0.08, size: 14, rot: 30, op: 0.4, color: colors.accent },
  { x: 0.88, y: 0.3, size: 22, rot: -10, op: 0.5, color: colors.accent },
  { x: 0.72, y: 0.8, size: 11, rot: 40, op: 0.3 },
  { x: 0.4, y: 0.9, size: 9, rot: -35, op: 0.3 },
];

/**
 * 배경에 흩날리는 나비 장식. 부모 View 위에 absolute로 깔린다.
 * (터치를 막지 않도록 pointerEvents="none")
 */
export function Butterflies({ flies = DEFAULT, style }: { flies?: Fly[]; style?: StyleProp<ViewStyle> }) {
  return (
    <View pointerEvents="none" style={[StyleSheet.absoluteFill, style]}>
      {flies.map((f, i) => (
        <MaterialCommunityIcons
          key={i}
          name={i % 2 === 0 ? 'butterfly' : 'butterfly-outline'}
          size={f.size}
          color={f.color ?? colors.primary}
          style={{
            position: 'absolute',
            left: `${f.x * 100}%`,
            top: `${f.y * 100}%`,
            opacity: f.op,
            transform: [{ rotate: `${f.rot}deg` }],
          }}
        />
      ))}
    </View>
  );
}

/** 라벤더 빛무리 (카드 뒤 은은한 광원) */
export function Glow({
  color = colors.primary,
  size = 220,
  style,
}: {
  color?: string;
  size?: number;
  style?: StyleProp<ViewStyle>;
}) {
  return (
    <View
      pointerEvents="none"
      style={[
        {
          position: 'absolute',
          width: size,
          height: size,
          borderRadius: size / 2,
          backgroundColor: color,
          opacity: 0.18,
        },
        style,
      ]}
    />
  );
}

/**
 * 컨테이너를 꽉 채우는 배경 이미지(cover). RN Web의 ImageBackground가 내부 이미지를
 * 원본 크기로 그리는 문제를 피하고, 인물이 있는 쪽(focusX 0~1)이 잘리지 않게 맞춘다.
 */
export function CoverImage({
  source,
  aspect,
  focusX = 0.5,
  focusY = 0.5,
  style,
}: {
  source: ImageSourcePropType;
  /** 이미지 가로/세로 비율 */
  aspect: number;
  /** 보여주고 싶은 지점의 가로 위치 (0=왼쪽 끝, 1=오른쪽 끝) */
  focusX?: number;
  focusY?: number;
  style?: StyleProp<ViewStyle>;
}) {
  const [box, setBox] = useState({ w: 0, h: 0 });
  let img: { width: number; height: number; left: number; top: number } | null = null;
  if (box.w && box.h) {
    const scale = Math.max(box.w / aspect, box.h); // 높이 기준
    const height = scale;
    const width = scale * aspect;
    const left = Math.min(0, Math.max(box.w - width, box.w / 2 - width * focusX));
    const top = Math.min(0, Math.max(box.h - height, box.h / 2 - height * focusY));
    img = { width, height, left, top };
  }
  return (
    <View
      pointerEvents="none"
      style={[StyleSheet.absoluteFill, { overflow: 'hidden' }, style]}
      onLayout={(e) => setBox({ w: e.nativeEvent.layout.width, h: e.nativeEvent.layout.height })}
    >
      {img && <Image source={source} style={{ position: 'absolute', ...img }} resizeMode="stretch" />}
    </View>
  );
}
