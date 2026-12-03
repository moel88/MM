import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { StoreProvider } from '../lib/store';
import { colors } from '../lib/theme';

export default function RootLayout() {
  return (
    <StoreProvider>
      <StatusBar style="dark" />
      <Stack
        screenOptions={{
          headerStyle: { backgroundColor: colors.bg },
          headerShadowVisible: false,
          headerTintColor: colors.text,
          headerTitleStyle: { fontWeight: '800' },
          headerBackButtonDisplayMode: 'minimal',
          contentStyle: { backgroundColor: colors.bg },
        }}
      >
        <Stack.Screen name="index" options={{ title: '단어마스터' }} />
        <Stack.Screen name="book/[bookId]" options={{ title: '' }} />
        <Stack.Screen name="study" options={{ title: '학습' }} />
        <Stack.Screen name="wrong" options={{ title: '오답노트' }} />
        <Stack.Screen name="stats" options={{ title: '학습 통계' }} />
      </Stack>
    </StoreProvider>
  );
}
