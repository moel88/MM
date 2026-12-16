# 전투 공통: 시야 배율과 맞을 때의 화면

> 옛 `CLAUDE.md`의 '기능별 규칙'에서 글자 그대로 옮긴 규칙이다. 모든 작업의 규칙과 차례표는 `CLAUDE.md`에 있다.

- **서버 감속이 시야를 흔들지 않게**. 방어·방어 파괴·R 감속 수정치가 클라이언트에 남아 있는 동안(방어나 R이 끝나고 1~2틱 늦게 풀린다)에도 시야 배율을 고정한다(`StandFovMixin`). 카게노 E의 감속(80%)과 스타플래티나 러시의 90% 감속도 같다(`StandClient.eWalking`, `StandRush.rushing`, 세 수정치를 모두 보는 `StandClient.skillSlowed`).
- **맞을 때 화면이 기울지 않는다** (2.110.1, 사용자 요청: '맞을때 화면 흔들리는 거 없애줘'. 물어서 답을 받았다: '마인크래프트의 기울임만 없애기'). 맵에서는 마인크래프트가 맞을 때 화면을 탁 기울였다 되돌리는 것(`GameRenderer.tiltViewWhenHurt`, 접근성 설정의 '피해 기울임')을 그리지 않는다. 살아 있을 때도, 죽었을 때도 같다(`GameRendererMixin`이 `MapClient.enabled()`면 취소). 스킬이 맞을 때 40블록 안 모두의 화면을 흔드는 모드 효과(`KagenoCamera.shake`·`CameraMixin`: 이소상 평타·R·T·Y·G, 카게노 스킬, 비트다운 등)는 그대로다(사용자 선택, 맞는 사람에게도). 맵 밖과 `/botand vanilla`인 사람은 마인크래프트대로 기운다. 다시 기울이지 않는다. 테스트: `AutoRespawnTest.noBlowTiltsTheViewOnTheMap`.
