#!/usr/bin/env python3
"""묶은 파일로 버전마다 서버를 실제로 켜고 끕니다. 버전을 고르는 규칙도 함께 확인합니다.

사용법: smoke.py mshl.jar 버전=자바폴더 ... (옛날 버전부터)
환경변수 SMOKE_CACHE에 폴더를 적으면 그 안의 버전별 폴더를 복사해 시작합니다(내려받기를 줄일 때 씁니다).
"""
import concurrent.futures, os, re, shutil, subprocess, sys, tempfile, time

jar = os.path.abspath(sys.argv[1])
versions = [s.split("=", 1) for s in sys.argv[2:]]
oldest, newest = versions[0][0], versions[-1][0]
root = tempfile.mkdtemp(prefix="mshl-smoke-")


def java(folder, home, *args, **options):
    return subprocess.Popen([os.path.join(home, "bin", "java"), "-Xmx1500M", "-jar", jar, *args], cwd=folder, stdin=subprocess.PIPE,
        stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace", **options)


def once(folder, home, *args):
    process = java(folder, home, *args)
    text, _ = process.communicate(timeout=120)
    return process.returncode, text


def check(index, version, home):
    folder = os.path.join(root, version)
    cache = os.environ.get("SMOKE_CACHE")
    if cache:
        shutil.copytree(os.path.join(cache, version), folder)
    else:
        os.mkdir(folder)
    open(os.path.join(folder, "eula.txt"), "w").write("eula=true\n")
    open(os.path.join(folder, "server.properties"), "w").write(f"server-port={25600 + index}\nlevel-type=minecraft\\:flat\nview-distance=4\n")
    problems, started = [], time.time()
    process = java(folder, home, "--mshl-version=" + version, "nogui")
    log = []
    ready = None
    for line in process.stdout:
        log.append(line)
        if ready is None and re.search(r"Done \([\d.]+s\)!", line):
            ready = time.time() - started
            process.stdin.write("stop\n")
            process.stdin.flush()
        if time.time() - started > 400:
            process.kill()
    text = "".join(log)
    if process.wait() != 0:
        problems.append(f"종료 코드 {process.returncode}")
    if ready is None:
        problems.append("켜지지 않음")
    if f"minecraft server version {version}" not in text.lower():
        problems.append("다른 버전이 켜짐")
    problems += [line.strip()[:200] for line in log if re.search(r"NoSuchMethod|NoClassDef|ClassNotFound|Exception in|Encountered an unexpected", line)]
    if ready is not None:
        # 적어 둔 버전이 없으면 월드의 버전을 따라야 합니다.
        code, said = once(folder, home, "--version")
        if f"마인크래프트 {version} 서버를 켭니다" not in said:
            problems.append(f"월드 버전을 따르지 않음({code}): {said[-300:]}")
        if version != oldest:
            code, said = once(folder, home, "--mshl-version=" + oldest, "--version")
            if code != 1 or "열 수 없습니다" not in said:
                problems.append(f"옛날 버전으로 여는 것을 막지 않음({code}): {said[-300:]}")
    return version, ready, problems, text


failed = False
with concurrent.futures.ThreadPoolExecutor(int(os.environ.get("SMOKE_JOBS", "2"))) as pool:
    for version, ready, problems, text in pool.map(lambda job: check(job[0], *job[1]), enumerate(versions)):
        print(f"{version}: " + (f"{ready:.1f}초 만에 켜짐" if ready else "켜지지 않음") + (", 문제 없음" if not problems else ""))
        if problems:
            failed = True
            print("\n".join("  문제: " + problem for problem in problems))
            print(text[-6000:])
for version, home in {home: (version, home) for version, home in versions}.values():
    folder = tempfile.mkdtemp(dir=root)
    code, said = once(folder, home, "--version")
    print(f"빈 폴더({os.path.basename(home)}): " + next((line for line in said.splitlines() if "[MSHL]" in line), said[-300:]))
    if f"마인크래프트 {version} 서버를 켭니다" not in said:
        failed = True
if versions[0][1] != versions[-1][1]:
    code, said = once(tempfile.mkdtemp(dir=root), versions[0][1], "--mshl-version=" + newest, "--version")
    print("자바가 옛날 것일 때: " + next((line for line in said.splitlines() if "[MSHL]" in line), said[-300:]))
    if code != 1 or "이상이 필요합니다" not in said:
        failed = True
shutil.rmtree(root)
sys.exit(1 if failed else 0)
