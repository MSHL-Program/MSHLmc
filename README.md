# MSHL

마인크래프트 Java 에디션 서버 구동기입니다. 파일 하나로 1.21.11, 26.1.2, 26.2, 26.3 서버를 켤 수 있습니다. Bukkit·Spigot·Paper 플러그인과의 호환성을 가장 중요하게 생각합니다.

> **개발 중입니다.** 주요 플러그인 9개의 [호환성 시험](docs/compatibility.md)은 통과했지만, 장시간 시험과 실제 플레이어 시험은 아직 하지 않았으므로 운영 서버에서는 사용하지 않는 것이 좋습니다.

## 원칙

- 월드 상태 변경과 플러그인 이벤트는 메인 스레드 하나에서만 처리합니다.
- 다른 스레드는 계산만 하고 결과를 메인 스레드에 넘깁니다.
- 실험 기능인 `region-ticking`만 예외입니다. 떨어진 구역의 몹을 여러 스레드에서 처리하며, 기본으로 꺼져 있습니다. 플러그인 이벤트는 이때도 메인 스레드에서만 처리합니다.
- 스레드 기능은 `config/mshl.yml`에서 하나씩 켜고 끌 수 있습니다.

## 버전 고르기

서버 폴더의 `mshl-version.txt`에 적힌 버전으로 켜집니다. 1.21.11은 Java 21, 26 버전은 Java 25가 필요합니다. 자세한 규칙은 [한 파일로 여러 버전 켜기](docs/versions.md)에 있습니다.

## 빌드

Git과 JDK가 필요합니다. 1.21.11은 JDK 21, 26 버전은 JDK 25를 씁니다. 아래는 1.21.11을 빌드하는 명령입니다.

```bash
./gradlew applyAllPatches
```

```bash
./gradlew createMojmapPaperclipJar
```

결과 파일은 `mshl-server/build/libs/`에 만들어집니다. 26 버전은 `versions/` 아래의 버전 폴더에서 같은 방법으로 빌드하며, 두 번째 명령만 다릅니다.

```bash
./gradlew createPaperclipJar
```

버전별 파일을 `버전=자바.jar` 형식의 이름으로 바꾸면 하나로 묶을 수 있습니다.

```bash
python3 launcher/build.py mshl.jar 1.21.11=21.jar 26.1.2=25.jar 26.2=25.jar 26.3=25.jar
```

## 개발 모드 스레드 검사

`-Dmshl.strict-threads=true`를 넣고 서버를 켜면, 메인 스레드가 아닌 곳에서 월드나 Bukkit API에 접근할 때 바로 오류가 납니다.

## 원작자

MSHL은 [Leaf](https://github.com/Winds-Studio/Leaf)의 포크입니다. [Paper](https://github.com/PaperMC/Paper), [Purpur](https://github.com/PurpurMC/Purpur), [Pufferfish](https://github.com/pufferfish-gg/Pufferfish), [Gale](https://github.com/GaleMC/Gale)을 비롯한 여러 프로젝트의 작업이 들어 있습니다. 각 패치의 원작자는 패치 머리말에 적혀 있습니다.

라이선스는 [LICENSE.md](LICENSE.md)를 참고해 주십시오.
