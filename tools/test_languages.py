"""Check both locale dictionaries, UI references and matching media labels."""
import re
from pathlib import Path
from xml.etree import ElementTree

root = Path(__file__).resolve().parents[1] / "android"
def strings(folder):
    entries = ElementTree.parse(root / "res" / folder / "strings.xml").getroot()
    result = {node.attrib["name"]: node.text.strip('"') for node in entries}
    assert len(entries) == len(result) and all(result.values())
    assert result["video_audio"] == result["video"] + "|" + result["audio"]
    assert result["image_video"] == result["image"] + "|" + result["video"]
    assert result["video_best_quality"].startswith(result["video"])
    assert result["best_quality"] in result["video_best_quality"]
    return result

en, ar = strings("values"), strings("values-ar")
assert en.keys() == ar.keys()
assert not re.search("[ء-ي]", "".join(en.values()))
refs = set()
for f in (root / "src").rglob("*.java"):
    refs.update(re.findall(r"R\.string\.(\w+)", f.read_text("utf-8")))
assert refs <= en.keys(), refs - en.keys()
print("PASS:", len(refs), "referenced labels in English and Arabic")
