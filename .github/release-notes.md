Minecraft 1.21.11용 MSHL **시험판**입니다. Bukkit·Spigot·Paper 플러그인을 그대로 쓸 수 있습니다.

## 쓰기 전에
- 며칠씩 켜 두는 시험과 실제 플레이어 시험은 아직 하지 않았습니다. **서버 폴더를 통째로 백업한 뒤** 사용해야 합니다.
- MSHL에서 쓰던 월드를 Paper로 되돌리는 것은 시험하지 않았습니다. 되돌릴 때는 백업을 사용하는 것이 안전합니다.
- Citizens는 시험하지 못했습니다.

## 실행 방법
Java 21이 필요합니다. 아래 `.jar` 파일을 서버 폴더에 넣고 실행합니다. 처음 실행할 때 Mojang에서 서버 파일을 받아 패치하므로 인터넷 연결이 필요합니다.

```
java -Xms4G -Xmx4G -jar 받은파일.jar nogui
```

## 확인한 내용
- 플러그인 9개(EssentialsX, LuckPerms, Vault, WorldEdit, WorldGuard, CoreProtect, ProtocolLib, PlaceholderAPI, Multiverse-Core)를 접속한 봇으로 써 보았고 Paper와 결과가 같았습니다. 자세한 내용은 `docs/compatibility.md`에 있습니다.
- 봇 100명이 움직이는 시험에서 위치 표시줄 개선을 켜면 TPS 20.0, 끄면 10.4였습니다. 측정 환경과 Paper 비교는 `docs/benchmark.md`에 있습니다.

## 라이선스
GPL-3.0입니다. 소스 코드는 이 릴리스의 태그에 있으며, 원작자는 `LICENSE.md`에 적혀 있습니다. Mojang이나 PaperMC와 관계없는 프로젝트입니다.
