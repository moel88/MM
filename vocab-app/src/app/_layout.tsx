import { useFonts } from 'expo-font';
import { SplashScreen, Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { useEffect } from 'react';
import { SettingsProvider } from '../lib/settings';
import { StoreProvider } from '../lib/store';
import { colors, fonts } from '../lib/theme';
import { loadEnglishVoices } from '../lib/tts';

SplashScreen.preventAutoHideAsync().catch(() => {});

export default function RootLayout() {
  const [fontsLoaded, fontError] = useFonts({
    [fonts.regular]: require('../../assets/fonts/Pretendard-Regular.otf'),
    [fonts.medium]: require('../../assets/fonts/Pretendard-Medium.otf'),
    [fonts.semibold]: require('../../assets/fonts/Pretendard-SemiBold.otf'),
    [fonts.bold]: require('../../assets/fonts/Pretendard-Bold.otf'),
  });

  useEffect(() => {
    if (fontsLoaded || fontError) SplashScreen.hideAsync().catch(() => {});
  }, [fontsLoaded, fontError]);

  useEffect(() => {
    // 영어 음성 목록을 미리 불러와 가장 좋은 음성을 자동 선택
    loadEnglishVoices().catch(() => {});
  }, []);

  if (!fontsLoaded && !fontError) return null;

  return (
    <SettingsProvider>
      <StoreProvider>
        <StatusBar style="light" />
        <Stack
          screenOptions={{
            headerStyle: { backgroundColor: colors.bg },
            headerShadowVisible: false,
            headerTintColor: colors.text,
            headerTitleStyle: { fontFamily: fonts.bold, fontSize: 18 },
            headerBackButtonDisplayMode: 'minimal',
            contentStyle: { backgroundColor: colors.bg },
          }}
        >
          <Stack.Screen name="index" options={{ headerShown: false }} />
          <Stack.Screen name="book/[bookId]" options={{ title: '' }} />
          <Stack.Screen name="study" options={{ title: '학습' }} />
          <Stack.Screen name="wrong" options={{ title: '오답노트' }} />
          <Stack.Screen name="stats" options={{ title: '학습 통계' }} />
          <Stack.Screen name="settings" options={{ title: '설정' }} />
        </Stack>
      </StoreProvider>
    </SettingsProvider>
  );
}
