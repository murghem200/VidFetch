"""Offline regression for image-only carousel and exact Instagram story selection."""
from pathlib import Path
import runpy
import sys
import zipfile
import tempfile
from unittest.mock import patch

root = Path(__file__).resolve().parents[1]
assets = root / "android/assets"
with tempfile.TemporaryDirectory() as tmp, zipfile.ZipFile(assets / "runtime.zip") as runtime:
    for entry in runtime.namelist():
        if entry.startswith("modules/"):
            runtime.extract(entry, tmp)
    sys.path.insert(0, str(Path(tmp) / "modules"))
    from yt_dlp.extractor.instagram import InstagramIE, InstagramStoryIE, _pk_to_id
    extract = runpy.run_path(str(assets / "instagram_media.py"))["public_media"]
    base = "https://www.instagram.com/"
    image = {"media_type": 1, "image_versions2": {"candidates": [
        {"url": "https://scontent.cdninstagram.com/example.jpg", "width": 1080, "height": 1920}]}}
    def post(self, url):
        return self._extract_product({"code": "parent", "carousel_media": [
            dict(image, pk="999998"), dict(image, pk="999999")]})
    def stories(self, url):
        for item in [dict(image, pk="111111"), dict(image, id="222222_345")]:
            self._extract_product(item)
    with patch.object(InstagramIE, "extract", post), patch.object(InstagramStoryIE, "extract", stories):
        assert len(extract(base + "p/" + _pk_to_id("999999") + "/")["carousel_media"]) == 2
        assert extract(base + "p/unrelated/") is None
        assert extract(base + "stories/example/222222/") == image
        assert extract(base + "stories/example/333333/") is None
        assert extract("https://www.instagram.com.example.org/p/parent/") is None
        assert extract(base + "stories/example/") is None
print("PASS: carousel child, unrelated post, exact image story, unrelated story, foreign host, missing ID")
