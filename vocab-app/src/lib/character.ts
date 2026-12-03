import type { ImageSourcePropType } from 'react-native';

/**
 * 앱 마스코트 캐릭터 설정.
 * 이미지는 assets/character/ 에 같은 파일명으로 넣으면 교체된다.
 *  - full.png  : 전신/반신 일러스트 (세로형 권장)
 *  - happy.png : 기쁜 표정 (결과 80% 이상)
 *  - sad.png   : 아쉬운 표정 (결과 50% 미만)
 *  - face.png  : 얼굴 아이콘 (정사각형)
 */
export const character = {
  name: '카스토리스',
  honorific: '카스토리스 님',
  images: {
    full: require('../../assets/character/full.png') as ImageSourcePropType,
    happy: require('../../assets/character/happy.png') as ImageSourcePropType,
    sad: require('../../assets/character/sad.png') as ImageSourcePropType,
    face: require('../../assets/character/face.png') as ImageSourcePropType,
  },
};

/** 홈 화면 인사말 (시간대별) – 창작 대사 */
export function homeLine(now = new Date()): string {
  const h = now.getHours();
  const pool =
    h < 5
      ? [
          '이렇게 늦은 시간까지… 무리하지는 마요. 몇 단어만 함께 보고 쉬어요.',
          '밤의 고요함 속에서는 단어가 더 잘 들려와요.',
        ]
      : h < 12
        ? [
            '좋은 아침이에요. 오늘의 첫 단어, 같이 외워볼까요?',
            '아침 공기처럼 맑은 머리로… 오늘은 어떤 단어를 만날까요.',
          ]
        : h < 18
          ? ['조금 지쳤나요? 그래도 한 걸음, 함께 나아가요.', '잊혀진 단어도 다시 불러오면 돼요. 제가 곁에 있을게요.']
          : [
              '오늘 하루 수고했어요. 마무리로 단어 몇 개만… 어때요?',
              '별이 뜨는 시간이에요. 조용히 복습하기 좋은 때죠.',
            ];
  return pool[now.getMinutes() % pool.length];
}

/** 정답/오답 시 짧은 반응 */
const CORRECT = [
  '맞았어요. 역시 당신이에요.',
  '정확해요… 잘 기억하고 있었네요.',
  '좋아요, 이 단어는 이제 당신의 것이에요.',
  '훌륭해요. 계속 가볼까요?',
];
const WRONG = [
  '괜찮아요. 잊는 건 다시 기억하기 위한 과정이니까요.',
  '이 단어는 오답노트에 담아둘게요. 다음엔 꼭.',
  '아쉬워요… 하지만 한 번 틀린 단어가 더 오래 남는 법이에요.',
  '천천히 다시 봐요. 서두를 필요 없어요.',
];

export function reactionLine(ok: boolean, seed: number): string {
  const pool = ok ? CORRECT : WRONG;
  return pool[Math.abs(seed) % pool.length];
}

/** 결과 화면 대사 */
export function resultLine(pct: number): { title: string; line: string; image: ImageSourcePropType } {
  if (pct === 100)
    return {
      title: '완벽해요',
      line: '하나도 틀리지 않았어요. 당신의 기억은… 정말 아름답네요.',
      image: character.images.happy,
    };
  if (pct >= 80)
    return {
      title: '아주 잘했어요',
      line: '거의 다 기억하고 있었어요. 남은 몇 개만 다시 보면 돼요.',
      image: character.images.happy,
    };
  if (pct >= 50)
    return {
      title: '조금만 더',
      line: '절반은 넘겼어요. 틀린 단어들을 한 번 더 불러와 볼까요?',
      image: character.images.full,
    };
  return {
    title: '다시 함께해요',
    line: '괜찮아요. 처음 만난 단어는 누구에게나 낯선 법이니까요.',
    image: character.images.sad,
  };
}
