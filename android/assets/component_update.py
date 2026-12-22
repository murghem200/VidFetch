"""Stage a complete compatible Python module set from the official PyPI index."""
import hashlib
import io
import json
import os
from pathlib import Path
import re
import shutil
import ssl
import sys
import tempfile
from urllib.parse import urlsplit
from urllib.request import build_opener, HTTPRedirectHandler, HTTPSHandler, Request
from zipfile import ZipFile

PACKAGES = ("yt_dlp", "yt_dlp_ejs", "certifi", "idna", "mutagen")
WHEEL_LIMIT = 12 * 1024 * 1024


def require(condition):
    if not condition:
        raise ValueError("Unsupported update")


def version(v):
    require(re.fullmatch(r"[0-9]{1,6}(?:\.[0-9]{1,6}){1,3}", v))
    return tuple(int(n) for n in v.split("."))


def compatible(requirement):
    for rule in (requirement or "").split(","):
        test = re.fullmatch(r"\s*(>=|<=|==|>|<)\s*(\d+(?:\.\d+){0,2})\s*", rule)
        if not test:
            return False
        op, v = test.groups()
        wanted = tuple(map(int, v.split(".")))
        current = sys.version_info[:len(wanted)]
        if not {">=":current >= wanted, "<=":current <= wanted, "==":current == wanted,
                ">":current > wanted, "<":current < wanted}[op]:
            return False
    return True


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def fetch(url, origin, limit):
    parts = urlsplit(url)
    require(parts.scheme == "https" and parts.netloc == origin and not parts.fragment)
    # Always use the certificate store bundled with the APK for update traffic.
    tls = ssl.create_default_context(cafile=os.environ["SSL_CERT_FILE"])
    client = build_opener(NoRedirect(), HTTPSHandler(context=tls))
    with client.open(Request(url, headers={"User-Agent": "VidFetch/3.5"}), timeout=20) as response:
        require(response.status == 200)
        data = response.read(limit + 1)
        require(0 < len(data) <= limit)
        return data


def release(name, pin=None):
    require(name in PACKAGES)
    if pin:
        version(pin)
    project = name.replace("_", "-")
    path = project + ("/" + pin if pin else "")
    record = json.loads(fetch("https://pypi.org/pypi/" + path + "/json", "pypi.org", 6000000))
    info = record["info"]
    require(info["name"].replace("-", "_").lower() == name)
    v = info["version"]
    version(v)
    require(not pin or pin == v)
    require(compatible(info["requires_python"]) and not info.get("yanked"))
    filename = f"{name}-{v}-py3-none-any.whl"
    wheel = next(w for w in record["urls"] if w["filename"] == filename and not w["yanked"])
    require(0 < wheel["size"] <= WHEEL_LIMIT and wheel["url"].endswith("/" + filename))
    require(re.fullmatch("[a-f0-9]{64}", wheel["digests"]["sha256"]))
    return v, wheel, info.get("requires_dist") or []


def unpack(name, v, wheel, data, folder):
    require(len(data) == wheel["size"])
    require(hashlib.sha256(data).hexdigest() == wheel["digests"]["sha256"])
    with ZipFile(io.BytesIO(data)) as archive:
        entries = archive.infolist()
        require(0 < len(entries) <= 6000 and sum(e.file_size for e in entries) <= 45000000)
        for entry in entries:
            if entry.is_dir():
                continue
            parts = entry.filename.split("/")
            require(len(parts) > 1 and all(p not in ("", ".", "..") for p in parts))
            require("\\" not in entry.filename and ":" not in entry.filename)
            if parts[0] == f"{name}-{v}.data":
                continue  # Desktop commands and completion files.
            require(parts[0] in (name, f"{name}-{v}.dist-info"))
            require(not entry.filename.lower().endswith((".so",".dll",".pth",".pyd",".dex",".pyc")))
            path = folder.joinpath(*parts)
            path.parent.mkdir(parents=True, exist_ok=True)
            with path.open("xb") as output:
                output.write(archive.read(entry))
            if os.name == "posix":
                path.chmod(0o400)


def validate(folder, versions):
    import importlib
    import importlib.metadata
    sys.path.insert(0, str(folder))
    for name in PACKAGES:
        package = importlib.import_module(name)
        require(Path(package.__file__).resolve().is_relative_to(folder.resolve()))
        require(importlib.metadata.version(name) == versions[name])
    from yt_dlp import YoutubeDL
    from yt_dlp.extractor.instagram import InstagramIE, InstagramStoryIE, _pk_to_id
    from certifi import where
    require(all(hasattr(ie, "_extract_product") for ie in (InstagramIE, InstagramStoryIE)))
    require(_pk_to_id("123456789") and Path(where()).is_file())
    ssl.create_default_context(cafile=where())
    with YoutubeDL({"quiet":True, "cachedir":False}, auto_init=False):
        pass


def update(parent, current, repair):
    selected = {}
    pin = None
    for name in PACKAGES:
        v, wheel, deps = release(name, pin if name == "yt_dlp_ejs" else None)
        if name == "yt_dlp":
            for dep in deps:
                match = re.match(r"yt-dlp-ejs\s*==\s*([0-9.]+)(?:\s*;|$)", dep)
                if match:
                    pin = match.group(1)
                    break
            require(pin)
        require(version(v) >= version(current[name]))
        selected[name] = (v, wheel)
    versions = {name: item[0] for name,item in selected.items()}
    if current == versions and not repair:
        return {"ok":True, "versions":versions}
    folder = Path(tempfile.mkdtemp(prefix="set-", dir=parent))
    try:
        for name, (v,wheel) in selected.items():
            data = fetch(wheel["url"], "files.pythonhosted.org", WHEEL_LIMIT)
            unpack(name, v, wheel, data, folder)
        validate(folder, versions)
        (folder / "ready").write_text(json.dumps(versions))
        return {"ok":True, "versions":versions, "directory":folder.name}
    except Exception:
        shutil.rmtree(folder, ignore_errors=True)
        raise


if __name__ == "__main__":
    try:
        result = update(Path(sys.argv[1]), json.loads(sys.argv[2]), sys.argv[3] == "repair")
    except Exception as exc:
        result = {"ok":False, "error":type(exc).__name__}
    print(json.dumps(result))
