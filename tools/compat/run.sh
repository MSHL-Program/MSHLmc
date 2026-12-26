#!/bin/bash
# 플러그인 시험입니다. 서버를 켜고 봇으로 플러그인을 써 본 뒤, 껐다 켜서 데이터가 남는지도 확인합니다.
# 사용법: run.sh 이름 서버jar 새작업폴더 플러그인폴더 포트 [JVM 옵션...]
# 작업 폴더는 비어 있어야 합니다. LPLIBS에 LuckPerms 라이브러리 폴더를 주면 미리 복사합니다.
HERE=$(cd "$(dirname "$0")" && pwd); N=$1; JAR=$2; W=$3; PLUGINS=$4; PORT=$5; shift 5
[ -e "$W" ] && [ -n "$(ls -A "$W")" ] && { echo "작업 폴더가 비어 있지 않습니다: $W"; exit 1; }
mkdir -p "$W/plugins/LuckPerms/libs"; cd "$W" || exit 1
cp "$JAR" server.jar; cp "$PLUGINS"/*.jar plugins/; [ -n "$LPLIBS" ] && cp "$LPLIBS"/*.jar plugins/LuckPerms/libs/
echo eula=true > eula.txt
printf 'online-mode=false\nserver-port=%s\nserver-ip=127.0.0.1\nlevel-seed=mshl\nview-distance=5\nspawn-protection=0\nallow-flight=true\n' "$PORT" > server.properties
for phase in first second; do
  rm -f in; mkfifo in; exec 3<>in
  java -Xms1G -Xmx2G "$@" -jar server.jar nogui <in >"$phase.log" 2>&1 & P=$!
  for _ in $(seq 200); do grep -q 'Done (' "$phase.log" && break; kill -0 $P 2>/dev/null || break; sleep 1; done
  if [ $phase = first ]; then
    echo 'op Admin' >&3
    for p in essentials.sethome essentials.home essentials.tpa essentials.pay essentials.balance essentials.msg; do echo "lp group default permission set $p true" >&3; sleep 0.4; done
    sleep 2
  fi
  timeout 280 node "$HERE/play.js" "$PORT" $phase 2>&1 | tee "$phase.bots" | sed "s/^/[$N] /"
  sleep 1; echo stop >&3
  for _ in $(seq 60); do kill -0 $P 2>/dev/null || break; sleep 1; done
  kill -0 $P 2>/dev/null && { echo "[$N] FAIL 서버가 종료되지 않음"; kill $P; }; wait $P; echo "[$N] $phase 종료 코드 $?"
  exec 3>&-
done
