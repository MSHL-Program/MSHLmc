#!/bin/bash
# 한 서버를 켜서 세 시나리오를 차례로 측정합니다.
# 사용법: run.sh 이름 서버.jar 작업폴더 기준월드폴더 측정플러그인.jar [측정초=30] [준비초=15]
# 기준 월드가 없으면 만들어서 저장합니다. 모든 서버가 같은 월드 사본에서 시작합니다.
# 서버는 CPU 0-2, 봇은 CPU 3에 고정합니다(코어 4개 기준, SERVER_CPUS와 BOT_CPUS로 변경).
set -u
NAME=$1; JAR=$(realpath "$2"); WORK=$3; BASE=$4; PLUGIN=$(realpath "$5"); SECS=${6:-30}; WARM=${7:-15}
PORT=${PORT:-25620}; BOTS=${BOTS:-20}; HERE=$(cd "$(dirname "$0")" && pwd)
rm -rf "$WORK/world" "$WORK/world_nether" "$WORK/world_the_end"
mkdir -p "$WORK/plugins"; cd "$WORK" || exit 1
cp "$JAR" server.jar; cp "$PLUGIN" plugins/MshlBench.jar; echo eula=true > eula.txt
[ -d "$BASE" ] && cp -r "$BASE" world
cat > server.properties <<P
online-mode=false
white-list=false
server-ip=127.0.0.1
server-port=$PORT
level-seed=mshl
view-distance=8
simulation-distance=8
gamemode=creative
force-gamemode=true
allow-flight=true
difficulty=normal
max-players=500
spawn-protection=0
P
rm -f in bin out.log bots.log; touch bots.log; mkfifo in bin; exec 3<>in 4<>bin
taskset -c "${SERVER_CPUS:-0-2}" java -Xms${HEAP:-4G} -Xmx${HEAP:-4G} ${GC:--XX:+UseG1GC} ${JVM_OPTS:-} -jar server.jar nogui <in >out.log 2>&1 & SP=$!
wait_for() { for _ in $(seq "$3"); do grep -q "$1" "$2" && return 0; kill -0 $SP 2>/dev/null || break; sleep 1; done; echo "$NAME: '$1' 대기 실패"; return 1; }
finish() { echo quit >&4; echo stop >&3; for _ in $(seq 60); do kill -0 $SP 2>/dev/null || return; sleep 1; done; kill $SP; }
wait_for 'Done (' out.log 180 || { finish; exit 1; }
if [ ! -d "$BASE" ]; then
  echo 'bench pregen' >&3; wait_for 'PREGEN DONE' out.log 600 || { finish; exit 1; }
  finish; cp -r world "$BASE"; rm -f "$BASE/session.lock"; echo "기준 월드 저장: $BASE"; exit 0
fi
echo 'gamerule advance_time false' >&3; echo 'gamerule advance_weather false' >&3
if [ "${SCENES:-}" = gen ]; then # 봇 없이 새 청크 900개를 만드는 시간을 잽니다. 첫 400개는 예열입니다.
  echo 'bench gen warmup 1000 20' >&3; wait_for 'RESULT.*warmup' out.log 200 || { finish; exit 1; }
  sleep 3; echo 'bench gen gen 2000 30' >&3; wait_for 'RESULT.*"gen"' out.log 300 || { finish; exit 1; }
  finish; grep -o 'RESULT .*"gen".*' out.log | sed "s/RESULT {/{\"server\":\"$NAME\",/"; exit 0
fi
# CMDS에 서버 명령을 ;로 나눠 적으면 측정 전에 실행합니다. 예: CMDS="time set night;weather clear"
IFS=';' read -ra EXTRA <<<"${CMDS:-}"; for c in "${EXTRA[@]}"; do echo "$c" >&3; done
if [ "${SCENES:-}" = crowd ]; then # 인원을 늘려 가며 잽니다. STAGES로 인원을 바꿉니다. CROWD=fight면 한곳에 모여 싸우고, CROWD="crowd fight"면 이동과 싸움을 이어서 잽니다. fly는 미리 만든 지역을 빠르게 날아다닙니다. JFR=이름을 주면 이름-장면.jfr로 기록합니다.
  echo 'gamerule spawn_radius 0' >&3
  for r in ${RULES:-}; do echo "gamerule ${r/=/ }" >&3; done # 예: RULES="locator_bar=false"
  taskset -c "${BOT_CPUS:-3}" node "$HERE/crowd.js" "$PORT" <bin >bots.log 2>&1 & BP=$!
  for n in ${STAGES:-50 100 200}; do
    echo "join $n" >&4
    for _ in $(seq 120); do [ "$(grep -c JOINED bots.log)" -ge "$n" ] && break; sleep 1; done
    for c in ${CROWD:-crowd}; do
      echo stop >&4; sleep 1; echo "bench $c" >&3; sleep 4; case $c in fight|fly) echo $c >&4;; *) echo move >&4;; esac; sleep $((WARM + n / 5))
      [ -n "${TOGGLE:-}" ] && echo "bench toggle $TOGGLE" >&3 # 측정하는 동안 이 설정을 번갈아 껐다 켭니다(설정 클래스 이름)
      echo 'stat warm' >&4; echo 'bench start' >&3; [ -n "${JFR:-}" ] && jcmd $SP JFR.start name=$c settings=profile filename="$JFR-$c.jfr" duration=${SECS}s >/dev/null; B0=$(awk '{print $14+$15}' /proc/$BP/stat); sleep "$SECS"
      B1=$(awk '{print $14+$15}' /proc/$BP/stat); echo "봇 CPU $c $n명: $(( (B1-B0)*100/$(getconf CLK_TCK)/SECS ))%"
      echo "bench stop $c$n" >&3; echo "stat $c$n" >&4; echo stop >&4; sleep 5; echo check >&4; sleep 1
    done
  done
  finish; kill $BP 2>/dev/null; grep -o 'RESULT .*' out.log | sed "s/RESULT {/{\"server\":\"$NAME\",/"; grep -ao 'TOGGLE .*' out.log
  grep -aE 'STAT|CHECK' bots.log; grep -aE 'KICK|ERROR' bots.log | cut -c1-200 | sort | uniq -c | head -5; exit 0
fi
taskset -c "${BOT_CPUS:-3}" node "$HERE/bots.js" "$PORT" "$BOTS" <bin >bots.log 2>&1 & BP=$!
for _ in $(seq 60); do [ "$(grep -c JOINED bots.log)" = "$BOTS" ] && break; sleep 1; done
for scene in ${SCENES:-roam farm explore}; do
  echo "bench scene $scene" >&3; sleep 3; echo "$scene" >&4; sleep "$WARM"
  echo chunks >&4; echo 'bench start' >&3; B0=$(awk '{print $14+$15}' /proc/$BP/stat); sleep "$SECS"
  B1=$(awk '{print $14+$15}' /proc/$BP/stat); echo "봇 CPU $scene: $(( (B1-B0)*100/$(getconf CLK_TCK)/SECS ))%"
  echo "bench stop $scene" >&3; echo chunks >&4; sleep 1
done
finish; kill $BP 2>/dev/null
grep -o 'RESULT .*' out.log | sed "s/RESULT {/{\"server\":\"$NAME\",/"
grep -ao 'PAUSES .*' out.log
grep -E 'CHUNKS|KICK|ERROR|END' bots.log | grep -v 'END.*socketClosed' | sort | uniq -c | head
grep -cE 'ERROR|Exception' out.log | sed 's/^/서버 오류 줄 수: /'
