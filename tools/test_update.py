"""Test update selection, staging and rejection without executing remote modules."""
import hashlib
import io
from pathlib import Path
import runpy
import tempfile
from unittest.mock import patch
import zipfile

m = runpy.run_path(str(Path(__file__).resolve().parents[1] / "android/assets/component_update.py"))
current = dict(yt_dlp="2026.12.12",yt_dlp_ejs="0.9.0",certifi="2026.11.20",idna="3.22",mutagen="1.48.1")
update = m["update"]
updated = dict(current, yt_dlp="2027.1.1", yt_dlp_ejs="0.10.0")
assert m["compatible"](">=3.11,<4") and not m["compatible"](">=4")
assert m["version"]("2027.1.1") > m["version"]("2026.12.12")


def wheel(path):
    output = io.BytesIO()
    with zipfile.ZipFile(output, "w") as z:
        z.writestr(path, b"# synthetic test fixture")
    data = output.getvalue()
    return dict(url=path.split("/")[0],size=len(data),digests={"sha256":hashlib.sha256(data).hexdigest()}),data


def reject(func):
    try:
        func()
    except ValueError:
        return
    raise AssertionError("unsafe update was accepted")


with tempfile.TemporaryDirectory() as tmp:
    root = Path(tmp)
    for bad in ("other/__init__.py","idna/../outside","idna/module.so","idna/inject.pth","/idna/file"):
        record,data = wheel(bad)
        reject(lambda:m["unpack"]("idna","1.0",record,data,root))
    record,data = wheel("idna/file.py")
    reject(lambda:m["unpack"]("idna","1.0",record,b"x"*len(data),root))
    reject(lambda:m["fetch"]("https://pypi.org.example.org/file","pypi.org",500))
    reject(lambda:m["fetch"]("http://pypi.org/file","pypi.org",500))
    reject(lambda:m["version"]("3.1rc1"))
    releases = current.copy()
    wheels = {name:wheel(name+"/__init__.py") for name in current}

    def release(name,pin):
        if name == "yt_dlp_ejs":
            assert pin == releases[name]
        return releases[name], wheels[name][0], ["yt-dlp-ejs=="+releases["yt_dlp_ejs"]+"; extra == 'default'"]

    with patch.dict(update.__globals__, release=release, fetch=lambda name,*a:wheels[name][1],
                    validate=lambda folder,versions:None):
        assert "directory" not in update(root,current,False)
        releases.update(updated)
        result = update(root,current,False)
        previous = root/result["directory"]
        assert (previous/"ready").is_file() and result["versions"] == updated
        releases["yt_dlp"] = "2025.1.1"
        reject(lambda:update(root,updated,False))
        releases.update(updated)
        with patch.dict(update.__globals__,validate=lambda *args:(_ for _ in ()).throw(ValueError())):
            reject(lambda:update(root,updated,True))
        assert list(root.iterdir()) == [previous] and (previous/"ready").is_file()
print("PASS unchanged and newer versions, EJS pin, downgrade, digest, origin, paths, failed candidate cleanup")
