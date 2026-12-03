import type { TextStyle } from 'react-native';

export const colors = {
  primary: '#5B5BD6',
  primaryDark: '#4338CA',
  primarySoft: '#EEF0FF',
  gradient: ['#6366F1', '#8B5CF6'] as const,
  accent: '#F59E0B',
  accentSoft: '#FFF4E0',
  bg: '#F3F4F8',
  card: '#FFFFFF',
  text: '#1A1D2E',
  text2: '#4A5068',
  muted: '#8A90A6',
  border: '#E6E8F0',
  success: '#16A34A',
  successSoft: '#E7F8EC',
  danger: '#E5484D',
  dangerSoft: '#FDECEC',
  warning: '#D97706',
  warningSoft: '#FFF4E0',
};

export const radius = { sm: 12, md: 16, lg: 22, xl: 28 };

export const fonts = {
  regular: 'Pretendard-Regular',
  medium: 'Pretendard-Medium',
  semibold: 'Pretendard-SemiBold',
  bold: 'Pretendard-Bold',
};

/** 폰트 웨이트 → 폰트 패밀리 (커스텀 폰트는 fontWeight 대신 패밀리로 지정) */
export const w = {
  regular: { fontFamily: fonts.regular } as TextStyle,
  medium: { fontFamily: fonts.medium } as TextStyle,
  semibold: { fontFamily: fonts.semibold } as TextStyle,
  bold: { fontFamily: fonts.bold } as TextStyle,
};

export const levelColor: Record<string, string> = {
  중등: '#0EA5E9',
  고등: '#8B5CF6',
  수능: '#EC4899',
};
export const levelSoft: Record<string, string> = {
  중등: '#E0F4FD',
  고등: '#F1EAFE',
  수능: '#FDE7F3',
};

export const shadow = {
  shadowColor: '#3B3F6B',
  shadowOpacity: 0.07,
  shadowRadius: 14,
  shadowOffset: { width: 0, height: 4 },
  elevation: 2,
};

export const shadowLg = {
  shadowColor: '#3B3F6B',
  shadowOpacity: 0.14,
  shadowRadius: 22,
  shadowOffset: { width: 0, height: 10 },
  elevation: 6,
};
