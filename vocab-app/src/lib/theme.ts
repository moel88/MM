import type { TextStyle } from 'react-native';

/**
 * "카스토리스" 테마: 깊은 밤의 보라, 라벤더, 나비의 연분홍.
 * 어두운 배경 위에 밝은 라벤더 글자로 가독성을 유지한다.
 */
export const colors = {
  primary: '#B49CFF',
  onPrimary: '#1B1340',
  primaryDark: '#8B6CF6',
  primarySoft: '#2E2459',
  gradient: ['#6D4BD8', '#B06AD9'] as const,
  gradientDeep: ['#241B4A', '#3A2A6E'] as const,
  accent: '#FF8FC1',
  accentSoft: '#3D2244',
  gold: '#F2CF8A',
  bg: '#140F2B',
  bg2: '#1B1538',
  card: '#221B45',
  cardAlt: '#2A2155',
  text: '#F1ECFF',
  text2: '#C9BFEA',
  muted: '#8E85B5',
  border: '#352B63',
  success: '#6EE7B7',
  successSoft: '#163A33',
  danger: '#FF8A9B',
  dangerSoft: '#452033',
  warning: '#FBBF77',
  warningSoft: '#3E2F22',
};

export const radius = { sm: 12, md: 16, lg: 22, xl: 28 };

export const fonts = {
  regular: 'Pretendard-Regular',
  medium: 'Pretendard-Medium',
  semibold: 'Pretendard-SemiBold',
  bold: 'Pretendard-Bold',
};

export const w = {
  regular: { fontFamily: fonts.regular } as TextStyle,
  medium: { fontFamily: fonts.medium } as TextStyle,
  semibold: { fontFamily: fonts.semibold } as TextStyle,
  bold: { fontFamily: fonts.bold } as TextStyle,
};

export const levelColor: Record<string, string> = {
  중등: '#7DD3FC',
  고등: '#C4B5FD',
  수능: '#F9A8D4',
};
export const levelSoft: Record<string, string> = {
  중등: '#1E3A55',
  고등: '#33296A',
  수능: '#4A2446',
};

export const shadow = {
  shadowColor: '#000',
  shadowOpacity: 0.35,
  shadowRadius: 14,
  shadowOffset: { width: 0, height: 6 },
  elevation: 3,
};

export const shadowLg = {
  shadowColor: '#000',
  shadowOpacity: 0.45,
  shadowRadius: 24,
  shadowOffset: { width: 0, height: 12 },
  elevation: 8,
};

/** 라벤더 빛 번짐 (주요 버튼/카드 강조용) */
export const glow = {
  shadowColor: '#B49CFF',
  shadowOpacity: 0.45,
  shadowRadius: 18,
  shadowOffset: { width: 0, height: 6 },
  elevation: 6,
};
