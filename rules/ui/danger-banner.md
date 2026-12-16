# 화면: 인컴뱃(위험) 배너

> 옛 `CLAUDE.md`의 '기능별 규칙'에서 글자 그대로 옮긴 규칙이다. 모든 작업의 규칙과 차례표는 `CLAUDE.md`에 있다. 옛 순서로 앞은 `rules/ui/gacha.md`, 뒤는 `rules/ui/cooldown-hud.md`.

- **인컴뱃(위험) 배너** (사용자 요청, 사용자가 보낸 스크린숏). G를 쓴 시전자에게 시전부터 끝까지 뜨는 빨간 알림은 화면 가운데 위에, 세 줄 "위험 / 목숨이 위태롭습니다! / (스탠드 보관 불가)"로 뜬다(`AtomicHud.LINES`). 굵은 빨간 명조에 어두운 테두리와 오른쪽 아래로 떨어진 검은 그림자를 둔다. 글꼴은 나눔명조 ExtraBold(OFL)를 배너 글자와 ASCII만 남기고 이름을 바꾼 'Botand Hud Serif'다(`tools/hud/build_font.py`, 라이선스 `third_party/nanum-myeongjo/OFL.txt`). 문구를 바꾸면 스크립트를 다시 돌린다. HP 그림이 가운데 가까이까지 오는 화면(GUI 배율이 큰 경우)에서는 HP 막대 위 가운데로 올라가고(자리가 모자라면 최소 0.7배까지 작게), 그래도 안 되면 그림 아래로 내려온다(`DangerBanner`, 테스트: `DangerBannerTest`). 뜨는 때(G 시전자에게만)는 바꾸지 않았다.
