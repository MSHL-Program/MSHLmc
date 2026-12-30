#!/usr/bin/env python3
"""실행기를 컴파일하고 버전마다 만든 MSHL 파일과 함께 한 파일로 묶습니다.

사용법: build.py 나올파일.jar 버전=자바.jar ...
예: build.py mshl.jar 1.21.11=21.jar 26.3=25.jar
"""
import glob, json, os, subprocess, sys, tempfile, zipfile

here = os.path.dirname(os.path.abspath(__file__))
out, specs = sys.argv[1], []
for path in sys.argv[2:]:
    version, java = os.path.basename(path)[:-len(".jar")].split("=")
    with zipfile.ZipFile(path) as jar:
        inside = json.loads(jar.read("version.json"))
    if inside["id"] != version or inside["java_version"] > int(java):
        sys.exit(f"{path}: 파일 안에는 {inside['id']}(자바 {inside['java_version']})이 들어 있습니다.")
    specs.append((inside["world_version"], f"{version}={java}={inside['world_version']}={path}"))
with tempfile.TemporaryDirectory() as classes:
    sources = glob.glob(os.path.join(here, "src/**/*.java"), recursive=True)
    subprocess.run(["javac", "--release", "8", "-Xlint:-options", "-encoding", "UTF-8", "-d", classes, *sources], check=True)
    subprocess.run([sys.executable, os.path.join(here, "bundle.py"), out, classes, *(spec for _, spec in sorted(specs))], check=True)
