"""Offline VidFetch 3.1 release check. Run after restore.py. Writes public metadata only."""
import hashlib
import io
import json
from pathlib import Path
import re
import sys
import zipfile

root = Path(__file__).resolve().parents[1]
out = root / "compliance"
pins = json.loads((root / "dependencies.json").read_text())
def digest(data):
    return hashlib.sha256(data).hexdigest()

def check(value, label):
    if not value:
        raise ValueError(label)

for name, expected in pins.items():
    check(digest((root / ".cache" / name).read_bytes()) == expected, name)

apk = Path(sys.argv[1])
check(digest(apk.read_bytes()) == "85d69ea5833e2feefec371f2dc72156c1249df285c18eb624b1bdd142a7f8596", "APK")
records = []
with zipfile.ZipFile(apk) as a:
    for name in a.namelist():
        if name.startswith("lib/") or name.startswith("assets/") and name != "assets/runtime.zip":
            check(a.read(name) == (root / "android" / name).read_bytes(), name)
        if name.startswith("lib/"):
            package = "ffmpeg" if "/libff" in name else "library"
            records.append([name, package, digest(a.read(name))])
    with zipfile.ZipFile(io.BytesIO(a.read("assets/runtime.zip"))) as z:
        with zipfile.ZipFile(root / "android/assets/runtime.zip") as restored:
            check(sorted(z.namelist()) == sorted(restored.namelist()), "runtime inventory")
            for name in sorted(z.namelist()):
                data = z.read(name)
                check(data == restored.read(name), name)
                if data.startswith(b"\x7fELF") or name.endswith(".a"):
                    package = {"python":"library", "ffmpeg":"ffmpeg"}[name.split("/")[0]]
                    records.append(["runtime/" + name, package, digest(data)])
                if ".dist-info/licenses/" in name:
                    label = name.split("/")[1].split("-")[0]
                    (out / "notices" / (label + ".txt")).write_bytes(data)
        js = z.read("modules/yt_dlp_ejs/yt/solver/lib.min.js")
        check(js.startswith(b"/*!") and b"*/" in js, "EJS header")
        (out / "notices/ejs-bundled.txt").write_bytes(b"\n".join(x.rstrip() for x in js.split(b"*/", 1)[0].splitlines()) + b"\n */\n")
        print("Runtime entries:", len(z.namelist()))
    flags = re.search(rb"--arch=aarch64 [ -~]*--enable-gpl[ -~]*", a.read("lib/arm64-v8a/libffmpeg.so"))[0]
    options = [item.decode() for item in flags.split() if item.startswith((b"--enable-", b"--disable-"))]
    (out / "ffmpeg-options.txt").write_bytes(("\n".join(options)+"\n").encode())
with zipfile.ZipFile(root / ".cache/jsoup-1.21.2.jar") as jar:
    check((root / "android/licenses/jsoup.txt").read_bytes() == jar.read("META-INF/jsoup/LICENSE"), "jsoup notice")
with (out / "native.tsv").open("w", encoding="utf-8", newline="\n") as f:
    f.write("path\taar-0.18.1\tsha256\n")
    for row in sorted(records):
        f.write("\t".join(row)+"\n")
print("Native ELF and static archives:", len(records))
