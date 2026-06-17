# RepairGUI

Paper 1.20.1용 GUI 수리 플러그인입니다.

## 기능
- `/수리` GUI 열기
- 왼쪽 슬롯에 수리할 장비, 오른쪽 슬롯에 수리권 배치
- 30 / 60 / 100 퍼센트 수리권 기본 제공
- PDC 기반 수리권 식별
- Citizens NPC 우클릭으로 수리 GUI 열기 지원

## 명령어
- `/수리`
- `/수리 reload`
- `/수리 list`
- `/수리 give <player> <ticket> [amount]`

## Citizens 연동
`config.yml`의 `citizens.enabled: true`로 켠 뒤 `npc-ids`에 NPC ID를 넣으면 됩니다.

## 빌드
```bash
mvn -q package
```
