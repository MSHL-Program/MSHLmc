Minecraft 1.21.11용 MSHL **시험판**입니다. Bukkit·Spigot·Paper 플러그인을 그대로 쓸 수 있습니다.

## 쓰기 전에
- 30분보다 오래 켜 두는 시험과 실제 플레이어 시험은 아직 하지 않았습니다. **서버 폴더를 통째로 백업한 뒤** 사용해야 합니다.
- MSHL에서 쓰던 월드를 Paper로 되돌리는 것은 시험하지 않았습니다. 되돌릴 때는 백업을 사용하는 것이 안전합니다.
- Citizens는 시험하지 못했습니다.

## 실행 방법
Java 21이 필요합니다. 아래 `.jar` 파일을 서버 폴더에 넣고 실행합니다. 처음 실행할 때 Mojang에서 서버 파일을 받아 패치하므로 인터넷 연결이 필요합니다.

```
java -Xms4G -Xmx4G -jar 받은파일.jar nogui
```

## 새로 켜 볼 수 있는 기능
둘 다 기본은 꺼져 있습니다. `config/mshl.yml`의 `async` 아래에서 켜고 서버를 다시 시작합니다.

```yaml
  parallel-mob-spawning:
    enabled: true
  region-ticking:
    enabled: true
```

- **`parallel-mob-spawning`:** 몹이 나올 자리를 여러 스레드에서 미리 찾습니다. 몹이 생성되는 결과는 바꾸지 않습니다.
- **`region-ticking` (실험 기능):** 서로 떨어진 구역의 몹을 여러 스레드에서 동시에 처리합니다. 플러그인 이벤트는 메인 스레드에서만 처리합니다. 몹을 처리하는 순서가 Paper와 다릅니다. **백업한 시험 서버에서만 켜야 합니다.**
- 구역 모드는 몹이 여러 곳에 흩어진 서버에 맞습니다. 몹이 한곳에 모이거나 플러그인이 몹 이벤트를 많이 들으면 빨라지지 않거나 조금 느려질 수 있습니다.

봇 20명, 코어 3개로 3번씩 잰 틱 처리 시간의 평균입니다.

| 시나리오 | Paper | MSHL 기본 설정 | 두 기능 켬 |
|---|---|---|---|
| 흩어진 농장 | 46.6ms | 34.4ms | 22.7ms |
| 공장 | 32.7ms | 29.3ms | 24.0ms |
| 이동 | 30.0ms | 28.8ms | 22.6ms |

## 확인한 내용
- 플러그인 9개(EssentialsX, LuckPerms, Vault, WorldEdit, WorldGuard, CoreProtect, ProtocolLib, PlaceholderAPI, Multiverse-Core)를 접속한 봇으로 써 보았고 Paper와 결과가 같았습니다. 자세한 내용은 `docs/compatibility.md`에 있습니다.
- 봇 100명이 움직이는 시험에서 위치 표시줄 개선을 켜면 TPS 20.0, 끄면 10.4였습니다. 측정 환경과 Paper 비교는 `docs/benchmark.md`에 있습니다.

## 라이선스
GPL-3.0입니다. 소스 코드는 이 릴리스의 태그에 있으며, 원작자는 `LICENSE.md`에 적혀 있습니다. Mojang이나 PaperMC와 관계없는 프로젝트입니다.
