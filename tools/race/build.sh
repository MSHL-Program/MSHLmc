#!/bin/bash
# 데이터 경합 검사 도구를 만듭니다. 사용법: build.sh 서버폴더 결과폴더
#   서버폴더: 한 번 실행해서 libraries 폴더가 생긴 서버 폴더 (ASM을 여기서 찾습니다)
# 서버를 켤 때 다음을 넣습니다. 서버가 수십 배 느려지므로 시험할 때만 씁니다.
#   -javaagent:결과폴더/agent.jar=결과폴더/boot.jar,결과파일.txt
set -e
cd "$(dirname "$0")"
OUT=$2; ASM=$(find "$1/libraries" -name 'asm-9*.jar' | sort | tail -1)
T=$(mktemp -d); mkdir -p "$OUT" "$T/boot" "$T/agent"
javac -d "$T/boot" Race.java
jar cf "$OUT/boot.jar" -C "$T/boot" .
javac -d "$T/agent" -cp "$T/boot:$ASM" RaceAgent.java
(cd "$T/agent" && jar xf "$ASM" org)
printf 'Premain-Class: RaceAgent\nCan-Retransform-Classes: true\nCan-Redefine-Classes: true\n' > "$T/m.txt"
jar cfm "$OUT/agent.jar" "$T/m.txt" -C "$T/agent" .
rm -r "$T"
