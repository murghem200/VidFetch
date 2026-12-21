"""Restore pinned upstream dependencies for a local ARM64 build."""
from pathlib import Path, PurePosixPath
import hashlib, io, json, stat, urllib.request, zipfile

root = Path(__file__).resolve().parent
app = root / "android"
cache = root / ".cache"
cache.mkdir(exist_ok=True)
native = app / "lib/arm64-v8a"
native.mkdir(parents=True, exist_ok=True)
(app / "deps").mkdir(exist_ok=True)
maven = "https://repo.maven.apache.org/maven2/"

def fetch(url):
    with urllib.request.urlopen(url, timeout=90) as response:
        return response.read()

def restore(name, digest):
    target = cache / name
    if target.exists():
        data = target.read_bytes()
    else:
        package, version = name.split("-")[:2]
        if name.endswith(".whl"):
            info = json.loads(fetch(f"https://pypi.org/pypi/{package}/{version}/json"))
            url = next(item["url"] for item in info["urls"] if item["filename"] == name)
        elif name.endswith(".jar"):
            url = maven + "org/jsoup/jsoup/1.21.2/" + name
        else:
            url = maven + f"io/github/junkfood02/youtubedl-android/{package}/0.18.1/{name}"
        data = fetch(url)
    if hashlib.sha256(data).hexdigest() != digest:
        raise ValueError("SHA-256 mismatch for " + name)
    target.write_bytes(data)
    print("Verified", name)
    return target

def bundle(source, prefix, dest):
    for entry in source.infolist():
        if entry.is_dir():
            continue
        path = PurePosixPath(entry.filename)
        if prefix == "modules" and path.parts[0].endswith(".data"):
            continue  # Desktop man pages and shell completions
        if path.is_absolute() or ".." in path.parts:
            raise ValueError(entry.filename)
        suffix = ".link" if stat.S_ISLNK(entry.external_attr >> 16) else ""
        dest.writestr(prefix + "/" + str(path) + suffix, source.read(entry))

pins = json.loads((root / "dependencies.json").read_text())
files = [restore(name, digest) for name, digest in pins.items() if not name.endswith(".jar")]
with zipfile.ZipFile(app / "assets/runtime.zip", "w", zipfile.ZIP_DEFLATED) as output:
    for file in files:
        if file.suffix == ".jar":
            (app / "deps" / file.name).write_bytes(file.read_bytes())
            continue
        with zipfile.ZipFile(file) as archive:
            if file.suffix == ".whl":
                bundle(archive, "modules", output)
                continue
            prefix = "python" if file.name.startswith("library") else "ffmpeg"
            for name in archive.namelist():
                if not name.startswith("jni/arm64-v8a/") or not name.endswith(".so"):
                    continue
                if name.endswith(".zip.so"):
                    with zipfile.ZipFile(io.BytesIO(archive.read(name))) as payload:
                        bundle(payload, prefix, output)
                elif not name.endswith("/libqjs.so"):
                    (native / Path(name).name).write_bytes(archive.read(name))

from source_build import compile_sources
compile_sources(root)
