#!/usr/bin/env python3
"""버전마다 만든 MSHL 실행 파일을 하나로 묶습니다.

사용법: bundle.py 나올파일.jar 실행기클래스폴더 버전=자바=데이터버전=파일.jar ...
버전은 옛날 것부터 적습니다. 여러 버전에 똑같이 들어 있는 라이브러리는 한 번만 넣습니다.
"""
import hashlib, os, sys, zipfile

out, classes, specs = sys.argv[1], sys.argv[2], [s.split("=", 3) for s in sys.argv[3:]]
TIME = (2026, 1, 1, 0, 0, 0)  # 내용이 같으면 언제 만들어도 같은 파일이 나옵니다.


def put(jar, name, data):
    info = zipfile.ZipInfo(name, TIME)
    info.compress_type = zipfile.ZIP_DEFLATED
    jar.writestr(info, data)


with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as jar:
    put(jar, "META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\nMain-Class: kr.maeshil.mshl.launcher.Main\r\n"
        "Enable-Native-Access: ALL-UNNAMED\r\nAdd-Opens: java.base/java.lang\r\n\r\n")
    seen, versions, total = set(), [], 0
    for version, java, data_version, path in specs:
        listing = []
        with zipfile.ZipFile(path) as source:
            for entry in source.infolist():
                if entry.is_dir():
                    continue
                data = source.read(entry)
                total += entry.compress_size
                digest = hashlib.sha256(data).hexdigest()
                listing.append(f"{digest}\t{entry.filename}")
                if digest not in seen:
                    seen.add(digest)
                    put(jar, f"META-INF/mshl/files/{digest}", data)
        text = "\n".join(listing) + "\n"
        put(jar, f"META-INF/mshl/{version}.list", text)
        versions.append("\t".join((version, java, data_version, hashlib.sha256(text.encode()).hexdigest()[:12])))
        license_file = zipfile.ZipFile(path)
        if "LICENSE.txt" in license_file.namelist() and "license" not in seen:
            seen.add("license")
            put(jar, "LICENSE.txt", license_file.read("LICENSE.txt"))
    put(jar, "META-INF/mshl/versions.list", "\n".join(versions) + "\n")
    for folder, _, files in sorted(os.walk(classes)):
        for file in sorted(files):
            full = os.path.join(folder, file)
            put(jar, os.path.relpath(full, classes).replace(os.sep, "/"), open(full, "rb").read())
print(f"{out}: {os.path.getsize(out) / 1e6:.0f}MB (따로 묶으면 {total / 1e6:.0f}MB)")
