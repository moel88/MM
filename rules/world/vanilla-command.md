# 월드: `/botand vanilla`

> 옛 `CLAUDE.md`의 '기능별 규칙'에서 글자 그대로 옮긴 규칙이다. 모든 작업의 규칙과 차례표는 `CLAUDE.md`에 있다. 옛 순서로 앞은 `rules/common/cutscene-glow.md`, 뒤는 `rules/common/death-respawn.md`.

- **`/botand vanilla`: 명령어를 친 사람만 바닐라 크리에이티브** (2.110.0, 사용자 요청: '이제 명령어 하나 추가하자 명령어를 입력하면 원래 크리에이티브 모드로 돌아오게 지금은 키배치나 모션이 전부 다르잖아 명령어 치면 키배치나 모션이나 전부 원래 바닐라 크리에이티브 모드로 돌아오게'. 물어서 답을 받았다: '명령어를 친 사람만', 이름 '/botand vanilla', 돌아올 때 '켜기 전 게임 모드로'). `/botand vanilla`(OP만: 크리에이티브를 주므로)를 치면 그 사람만 크리에이티브가 되고 그 사람에게만 맵이 꺼진다(`map/VanillaMode`, `MapGate.enabled(PlayerEntity)`). 다시 치거나 `/botand vanilla off`면 켜기 전 게임 모드로 돌아오고 맵이 다시 켜진다(`/botand vanilla on`은 켜기만). 월드 전체를 끄는 `/botand map disable`은 그대로다.
  - 그 사람의 화면: 접속자가 맵이 꺼졌다고 들어(`MapGate.sync`가 그 사람에게만 꺼짐을 보냄) 키 배치(`MapControls`가 원래대로 되돌림)·카메라(마인크래프트 1인칭·F5)·HUD·메뉴·모션이 모두 마인크래프트 그대로다. 그 사람의 화면에서는 다른 사람도 마인크래프트 모습으로 보인다.
  - 서버의 맵 규칙도 그 사람에게서 빠진다: 스탠드·캐릭터 없음(`StandManager.has`, 스탠드는 들어간다), 맨손 콤보 대신 마인크래프트 공격(`CombatManager`), 마인크래프트 체력·배고픔(`ProgressManager.applyHealth`), 마인크래프트 사망 화면(`AutoRespawn`), 컷씬 스킬의 빛·히트 수 없음.
  - 다른 사람의 스킬은 그 사람을 잡거나 치지 않는다: 그 사람과의 PvP를 양쪽 다 끈다(`BossPvpMixin`의 `shouldDamagePlayer`: 거의 모든 스킬이 이것을 묻는다). 카게노 R·H는 잡지 않고(`KagenoManager.near`), 붙잡히지 않으며(`frozen`), 시간 정지도 지나친다(`StarPlatinumTimeStop.passedBy`).
  - 모든 접속자가 그 사람의 몸을 마인크래프트 모션으로 그린다(`CombatClient.animate`). 서버가 플레이어 추적 데이터의 스탠드 바이트 비트 2로 알린다(`VanillaHolder`, `PlayerStandMixin`: 옛 접속자는 이 비트를 모르고 지나간다).
  - 월드에 저장된다(`MapState`의 `Vanilla`: 사람마다 켜기 전 게임 모드). 부활·차원 이동·나갔다 들어와도 끌 때까지 유지된다.
  - 내가 정한 것(바꿀 수 있다고 알렸다): OP만 쓴다, 다른 사람의 스킬에서 빠진다, 스탠드는 들어가 돌아온 뒤 다시 꺼내야 한다, 끌 때 맵 체력이 다시 걸린다, 끌 때까지 저장해 둔다. 테스트: `VanillaModeTest`. 확인: `MP_ONLY=vanilla`.
