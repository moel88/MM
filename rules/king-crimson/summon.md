# 킹 크림슨: 스탠드 (Q 소환, 체력, 얻는 법)

> 킹 크림슨의 규칙이다(2.235.0에 만듦). 모든 작업의 규칙과 차례표는 `CLAUDE.md`에 있다. 모델은 `rules/king-crimson/model.md`, 자세와 쉬는 동작은 `rules/king-crimson/idle.md`, 평타는 `rules/king-crimson/m1.md`, E는 `rules/king-crimson/e-heavy.md`, R은 `rules/king-crimson/r-erase.md`, Y는 `rules/king-crimson/y-clone.md`, 아우라는 `rules/stands/aura.md`, 화살은 `rules/stands/arrow.md`, 체력은 `rules/common/health.md`.

- **킹 크림슨 스탠드 (Q로 소환)** (2.235.0). 2.234.0까지 킹 크림슨은 조각상(`/botand crimson`)뿐이었다. 사용자가 첫 스킬 R을 요청해('R스킬 만들자 …', `r-erase.md`) 스킬을 쓸 수 있는 진짜 스탠드가 되었다. 스탠드 id `king_crimson`(`StandStats`, 한국어 이름 '킹 크림슨', 메뉴의 '현재 스탠드'에도 나온다). 맵에서 Q로 꺼내고 넣는다: 서버는 다른 스탠드의 것 그대로다(`StandSummon.canBeOut`·`StandManager.kingCrimson`, 추적 바이트, 죽거나 자거나 맵을 벗어나거나 다른 스탠드가 되면 저절로 들어감, 연타 8틱 제한). 스탠드 화살로 얻고(`rules/stands/arrow.md`: 죽음 20%, 다섯 스탠드가 16%씩), 관리자는 `/botand progress stand <대상> king_crimson`으로도 준다. 조각상 명령은 그대로 있다.
  - **체력 350** (2.237.0, 사용자 요청: '그리고 킹크림슨 체력을 350으로 너프해줘'. 그 전에는 내가 추천한 400이었다). `StandStats.KING_CRIMSON_HEALTH`.
  - 평타는 스탠드의 네 타다(2.244.0, `m1.md`. 2.243.1까지는 스탠드가 나와 있어도 맨손이었다). 스킬은 E(2.241.0, `e-heavy.md`), R(`r-erase.md`), T(2.242.0, `t-counter.md`), Y(2.236.0, `y-clone.md`), H(2.239.0, `h-epitaph.md`) 다섯이고, G·Z는 아무 일도 하지 않는다. H에 걸려 낙인이 찍힌 적의 등을 평타로 치면 킹 크림슨이 그 등을 꿰뚫는다(2.240.0, `h-epitaph.md`의 '등 뒤 일격'). 다른 스킬은 사용자가 알려 줄 때 만든다. 스탠드가 들어가 있으면 평타는 맨손이고(`rules/common/base-motion.md`) E·R·T·Y·H는 아무 일도 하지 않는다. H는 켜 둔 채 스탠드를 넣으면 끝난다.
  - 그리기(`client/stand/CrimsonPresence`, 월드에 넣지 않는 몸 `CrimsonPuppet`, 시간표 `CrimsonTimeline`, 모습 `stand/KingCrimsonLook`, 렌더러 `KingCrimsonRenderer`): 다른 스탠드와 같은 방식이다. 사용자 오른쪽 뒤(`StandPresence.RIGHT`·`BACK`·`UP`)에 떠서 용수철로 따라가고(`GoldFollow`), 따라 움직이면 몸 전체가 앞과 옆으로 기운다.
    - 나올 때: 사용자 몸에서 0.3초 동안 제자리로 튀어나온다. 웅크린 몸을 덮었던 붉은 껍데기를 깨고 제왕의 자세로 펴졌다가 2.25초에 쉬는 자세가 된다(`idle.md`의 '나오기'와 같은 시간표). 들어갈 때: 다시 웅크리며 0.3초 동안 사용자 몸으로 빨려 든다. 두 때 모두 옅은 진홍 잔상 셋이 뒤를 따른다. 도중에 Q를 다시 누르면 그때의 모습에서 0.2초 안에 이어받는다.
    - 쉬는 동안에는 조각상이 하던 것을 그대로 한다: 숨, 버릇, 가끔 하는 동작 다섯(`idle.md`). 언제 하는지는 다른 스탠드처럼 `StandIdle`이 정한다. 스킬을 쓰면 하던 동작은 그 자리에 멈춘 채 스킬의 자세로 넘어간다(`CrimsonPresence.Kept`).
    - 아우라는 다른 스탠드처럼 스탠드와 사용자의 몸을 함께 두른다. R이 시간을 지우는 순간 스탠드 허리의 시계와 사용자의 시계가 부서졌다가 다시 쌓인다.
    - 시간 정지에 멈춘 사용자의 것은 멈춘 그대로 선다.
  - 소리: 꺼낼 때는 **소리가 없다**(소리는 사용자의 녹음으로만 넣는다: 녹음을 받으면 `StandCall`에 넣는다). 넣을 때는 다른 스탠드와 같은 소리다.
  - 스킨은 없다. 만들면 `rules/stands/skins.md`를 따른다.
  - 쿨타임 표시: 평타의 쉼이 한 칸('평타'), E가 한 칸('연속 강타'), R이 한 칸(왼쪽 HP 그림 아래 목록의 '강펀치', 홀드로 썼으면 '시간 삭제'), T가 한 칸('예지 반격'), Y가 한 칸('분신'), H가 한 칸('에피타프')이다(`rules/ui/cooldown-hud.md`).
  - 내가 정한 것(바꿀 수 있다고 알렸다): 스탠드 화살에 넣은 것과 16%씩, 꺼낼 때 소리 없음, 스킨이 없는 것, 쉬는 동작과 아우라를 조각상의 것 그대로 쓴 것.
  - 테스트: `StandCallTest`(나올 때와 들어갈 때의 소리), `ProgressionTest`(체력), `StandArrowRulesTest`(몫), `CrimsonTimelineTest`(나오기), `CooldownHudTest`(표시).
