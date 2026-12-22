"""Exercise the literal StoryMovie command on a desktop FFmpeg installation."""
import json
import subprocess
import tempfile
from pathlib import Path

source = Path(__file__).resolve().parents[1] / "android/src/app/marsa/StoryMovie.java"
args = source.read_text(encoding="utf8").split("true,360,", 1)[1].split(");", 1)[0]
for expr, value in [("image.toString()", "data.part"), ("audio.toString()", "sound.part"),
                    ("Double.toString(job.duration)", "3.0"), ("out.toString()", "result.mp4")]:
    args = args.replace(expr, json.dumps(value))
command = json.loads("[" + args + "]")
with tempfile.TemporaryDirectory() as directory:
    def ff(*items):
        subprocess.run(["ffmpeg", "-nostdin", "-loglevel", "error", "-y", *items],
                       cwd=directory, check=True)

    ff("-f", "lavfi", "-i", "color=c=maroon:s=720x1280", "-frames:v", "1", "image.jpg")
    ff("-f", "lavfi", "-i", "sine=frequency=523:duration=3", "-c:a", "aac", "tone.m4a")
    for src, dst in [("image.jpg", "data.part"), ("tone.m4a", "sound.part")]:
        (Path(directory) / src).rename(Path(directory) / dst)
    ff(*command)
    info = json.loads(subprocess.check_output(["ffprobe", "-v", "error", "-show_streams",
                                              "-of", "json", "result.mp4"], cwd=directory))
    video, audio = info["streams"]
    assert (video["codec_name"], video["width"], video["height"]) == ("h264", 720, 1280)
    assert audio["codec_name"] == "aac"
    assert all(abs(float(s["duration"]) - 3) < .12 for s in (audio, video))
    ff("-xerror", "-i", "result.mp4", "-map", "0:v", "-map", "0:a", "-f", "null", "-")
    print("PASS desktop FFmpeg converted JPEG + AAC to 3 s H.264/AAC 720x1280 MP4")
