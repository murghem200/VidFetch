"""Verify the seven published Python source archives against the restored APK payload."""
import hashlib
import io
import json
from pathlib import Path
import tarfile
from urllib.request import urlopen
from zipfile import ZipFile

here = Path(__file__).resolve().parent
cache = here.parent / ".cache"
with ZipFile(here.parent / "android/assets/runtime.zip") as runtime:
    for package, pin in json.loads((here / "python-sources.json").read_text()).items():
        url = pin["url"]
        archive = cache / url.split("/")[-1]
        if archive.exists():
            data = archive.read_bytes()
        else:
            with urlopen(url, timeout=90) as response:
                data = response.read()
        if hashlib.sha256(data).hexdigest() != pin["sha256"]:
            raise ValueError(package)
        archive.write_bytes(data)
        nested = package in ("mutagen_legacy", "pycryptodomex")
        base = "python/usr/lib/python3.12/site-packages/" if nested else "modules/"
        module = {"mutagen_legacy": "mutagen", "pycryptodomex": "Cryptodome"}.get(package, package)
        count = 0
        with tarfile.open(fileobj=io.BytesIO(data)) as src:
            files = {m.name.split("/", 1)[-1]: m for m in src.getmembers() if m.isfile()}
            for name in runtime.namelist():
                if not name.startswith(base + module + "/") or not name.endswith(".py"):
                    continue
                path = name[len(base):]
                entry = next((files[p + path] for p in ("", "src/", "lib/") if p + path in files), None)
                if not entry or src.extractfile(entry).read() != runtime.read(name):
                    raise ValueError(name)
                count += 1
        if not count:
            raise ValueError(module)
        print(package, count)
