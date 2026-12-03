# 단어마스터 (vocab-app)

수험생용 영단어 암기 안드로이드 앱. Expo (React Native) + Expo Router로 만들었고, 단어 데이터가 앱에 내장되어 오프라인에서 동작합니다.

## 단어장 (총 9,330단어)

| ID | 단어장 | 단어 수 | Day | 출처 |
|---|---|---|---|---|
| `ms-basic` | 중등 BASIC | 800 | 40 | Word Master (2022) |
| `ms-adv` | 중등 실력 | 1,200 | 40 | Word Master (2022) |
| `ms-hard` | 중등 고난도 | 2,980 (기본 900 + Plus 2,080) | 30 | Word Master (2022) |
| `hs-basic` | 고등 Basic | 1,150 | 30 | Word Master |
| `hs-complete` | 고등 Complete | 1,200 | 40 | Word Master (2025) |
| `essential-2000` | 필수 영단어 2000 | 2,000 | 50 | PDF |

Word Master 원본 시트에 "뜻축소" 시트가 있는 단어장은 축소된 뜻을 문제/보기에 쓰고, 원본 뜻은 정답 공개 시 함께 보여 줍니다.

## 학습 방식 4가지

1. **보고 고르기** – 영단어를 보고 뜻을 4개 중 선택
2. **보고 쓰기** – 영단어를 보고 뜻을 직접 입력
3. **듣고 고르기** – 영단어를 숨기고 발음(TTS)만 듣고 4개 중 선택
4. **듣고 쓰기** – 발음만 듣고 뜻을 직접 입력

주관식 채점(`src/lib/grading.ts`)은 뜻을 `,` `;`로 나눈 항목 중 하나만 맞아도 정답으로 처리하고, `발달[발전]하다` 같은 대괄호 표기와 `(…)` 보조 설명, `하다/적인/의` 같은 어미 차이를 허용합니다. 그래도 오답 처리된 경우 **"사실 맞았어요"** 버튼으로 정답 처리할 수 있습니다.

## 기타 기능

- Day 다중 선택, 문제 수 제한(10/20/30/전체), +Plus 단어 포함 토글(고난도)
- 결과 화면에서 틀린 단어만 다시 풀기
- 오답노트: 틀린 단어가 자동으로 모이고, 연속 2회 정답 시 졸업
- 학습 통계: 방식별 정답률, 최근 학습 기록
- 기록은 기기 내 AsyncStorage에 저장

## 실행

```bash
cd vocab-app
npm install
npx expo start            # Expo Go 앱으로 QR 스캔 (Android)
npx expo start --web      # 브라우저에서 확인
```

APK 빌드(EAS):

```bash
npx eas-cli@latest build --platform android --profile preview
```

## 개발

```bash
npx tsc --noEmit          # 타입체크
npx prettier --write src  # 포맷
```

단어 데이터는 `src/data/books/*.json`이며, 원본 엑셀/PDF에서 `scripts/convert_wordbooks.py <원본 폴더> src/data/books`로 다시 생성할 수 있습니다 (openpyxl, pdfplumber 필요).

## 구조

```
src/
  app/              # Expo Router 화면
    index.tsx       # 홈 (단어장 목록·오늘의 학습)
    book/[bookId]   # Day·학습방식 선택
    study.tsx       # 4가지 모드 퀴즈 + 결과
    wrong.tsx       # 오답노트
    stats.tsx       # 학습 통계
  components/ui.tsx # 공용 UI
  lib/
    books.ts        # 단어장 로딩, 보기 생성
    grading.ts      # 주관식 채점
    store.tsx       # 학습 기록 저장 (AsyncStorage)
    tts.ts          # 발음 재생 (expo-speech)
    types.ts
  data/books/       # 단어장 JSON
```
