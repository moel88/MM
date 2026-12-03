import type { ImageSourcePropType } from 'react-native';

/**
 * 앱 마스코트 "카스토리스" 이미지 모음.
 * 원본 자료집 번호: bg-home=A01, bg-stars=A03, bg-book=A10, full-default=B01, full-dress=B03,
 * poster-farewell=B05, poster-flower=B06, st-*=C01~C08, face-*=D01~D06, profile=F02/F03.
 * 이미지 권리는 각 권리자(HoYoverse)에 있으며 개인 사용 목적.
 */
export const img = {
  bgHome: require('../../assets/character/bg-home.webp') as ImageSourcePropType,
  bgStars: require('../../assets/character/bg-stars.webp') as ImageSourcePropType,
  bgBook: require('../../assets/character/bg-book.webp') as ImageSourcePropType,
  fullDefault: require('../../assets/character/full-default.webp') as ImageSourcePropType,
  fullDress: require('../../assets/character/full-dress.webp') as ImageSourcePropType,
  posterFarewell: require('../../assets/character/poster-farewell.webp') as ImageSourcePropType,
  posterFlower: require('../../assets/character/poster-flower.webp') as ImageSourcePropType,
  stButterfly: require('../../assets/character/st-butterfly.webp') as ImageSourcePropType,
  stWistful: require('../../assets/character/st-wistful.webp') as ImageSourcePropType,
  stBlush: require('../../assets/character/st-blush.webp') as ImageSourcePropType,
  stWriting: require('../../assets/character/st-writing.webp') as ImageSourcePropType,
  stShake: require('../../assets/character/st-shake.webp') as ImageSourcePropType,
  stCoffee: require('../../assets/character/st-coffee.webp') as ImageSourcePropType,
  stSmile: require('../../assets/character/st-smile.webp') as ImageSourcePropType,
  faceRelaxed: require('../../assets/character/face-relaxed.webp') as ImageSourcePropType,
  faceGentle: require('../../assets/character/face-gentle.webp') as ImageSourcePropType,
  faceShy: require('../../assets/character/face-shy.webp') as ImageSourcePropType,
  faceSurprised: require('../../assets/character/face-surprised.webp') as ImageSourcePropType,
  faceConfused: require('../../assets/character/face-confused.webp') as ImageSourcePropType,
  faceGrumpy: require('../../assets/character/face-grumpy.webp') as ImageSourcePropType,
  profile: require('../../assets/character/profile.webp') as ImageSourcePropType,
  profileDress: require('../../assets/character/profile-dress.webp') as ImageSourcePropType,
};

export const character = {
  name: '카스토리스',
  images: {
    full: img.fullDefault,
    happy: img.fullDress,
    sad: img.posterFlower,
    face: img.profile,
  },
};

/** 학습 방식별 스티커 */
export const modeSticker: Record<string, ImageSourcePropType> = {
  'see-choice': img.stButterfly,
  'see-type': img.stWriting,
  'hear-choice': img.stSmile,
  'hear-type': img.stCoffee,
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

/** 정답/오답 시 짧은 반응 + 표정/스티커 */
const CORRECT: { line: string; face: ImageSourcePropType; sticker: ImageSourcePropType }[] = [
  { line: '맞았어요. 역시 당신이에요.', face: img.faceGentle, sticker: img.stBlush },
  { line: '정확해요… 잘 기억하고 있었네요.', face: img.faceShy, sticker: img.stSmile },
  { line: '좋아요, 이 단어는 이제 당신의 것이에요.', face: img.faceGentle, sticker: img.stButterfly },
  { line: '훌륭해요. 계속 가볼까요?', face: img.faceRelaxed, sticker: img.stBlush },
];
const WRONG: { line: string; face: ImageSourcePropType; sticker: ImageSourcePropType }[] = [
  { line: '괜찮아요. 잊는 건 다시 기억하기 위한 과정이니까요.', face: img.faceConfused, sticker: img.stWistful },
  { line: '이 단어는 오답노트에 담아둘게요. 다음엔 꼭.', face: img.faceSurprised, sticker: img.stShake },
  { line: '아쉬워요… 하지만 한 번 틀린 단어가 더 오래 남는 법이에요.', face: img.faceGrumpy, sticker: img.stWistful },
  { line: '천천히 다시 봐요. 서두를 필요 없어요.', face: img.faceRelaxed, sticker: img.stShake },
];

export function reaction(ok: boolean, seed: number) {
  const pool = ok ? CORRECT : WRONG;
  return pool[Math.abs(seed) % pool.length];
}
export const reactionLine = (ok: boolean, seed: number) => reaction(ok, seed).line;

/** 결과 화면 대사 */
export function resultLine(pct: number): {
  title: string;
  line: string;
  image: ImageSourcePropType;
  /** 투명 전신(true)인지 포스터(false)인지 – 배치 방식이 다름 */
  cutout: boolean;
} {
  if (pct === 100)
    return {
      title: '완벽해요',
      line: '하나도 틀리지 않았어요. 당신의 기억은… 정말 아름답네요.',
      image: img.fullDress,
      cutout: true,
    };
  if (pct >= 80)
    return {
      title: '아주 잘했어요',
      line: '거의 다 기억하고 있었어요. 남은 몇 개만 다시 보면 돼요.',
      image: img.fullDefault,
      cutout: true,
    };
  if (pct >= 50)
    return {
      title: '조금만 더',
      line: '절반은 넘겼어요. 틀린 단어들을 한 번 더 불러와 볼까요?',
      image: img.posterFarewell,
      cutout: false,
    };
  return {
    title: '다시 함께해요',
    line: '괜찮아요. 처음 만난 단어는 누구에게나 낯선 법이니까요.',
    image: img.posterFlower,
    cutout: false,
  };
}
