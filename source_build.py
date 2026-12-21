"""Compile the QuickJS command and jsoup from pinned sources on Windows."""
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import tarfile
import tempfile
import urllib.request
import zipfile

MAVEN = "https://repo.maven.apache.org/maven2/org/"
SOURCES = {
    "https://bellard.org/quickjs/quickjs-2025-04-26.tar.xz": "2f20074c25166ef6f781f381c50d57b502cb85d470d639abccebbef7954c83bf",
    MAVEN + "jsoup/jsoup/1.21.2/jsoup-1.21.2-sources.jar": "2cbf6a46b1af6bace17f25b3bedb1b0e5d56882083918c30c27608e188870a73",
    MAVEN + "jspecify/jspecify/1.0.0/jspecify-1.0.0-sources.jar": "adf0898191d55937fb3192ba971826f4f294292c4a960740f3c27310e7b70296",
}

def compile_sources(root):
    cache = root / ".cache"
    previous = Path.cwd()
    with tempfile.TemporaryDirectory(dir=cache) as tmp:
        try:
            os.chdir(tmp)
            for url, expected in SOURCES.items():
                f = cache / url.split("/")[-1]
                if not f.exists():
                    with urllib.request.urlopen(url, timeout=100) as response:
                        f.write_bytes(response.read())
                if hashlib.sha256(f.read_bytes()).hexdigest() != expected:
                    raise ValueError(f.name)
                if f.suffix == ".xz":
                    with tarfile.open(f) as src:
                        src.extractall(filter="data")
                else:
                    with zipfile.ZipFile(f) as src:
                        src.extractall(f.name.split("-")[0])
            build()
            shutil.copyfile("libqjs.so", root / "android/lib/arm64-v8a/libqjs.so")
            shutil.copyfile("jsoup-1.21.2.jar", root / "android/deps/jsoup-1.21.2.jar")
        finally:
            os.chdir(previous)

def build():
    jdk=Path(os.environ['JAVA_HOME'])/'bin'
    clang=Path(os.environ['ANDROID_NDK_HOME'])/'toolchains/llvm/prebuilt/windows-x86_64/bin/clang.exe'
    q=Path('quickjs-2025-04-26')
    p=q/'qjs.c'
    p.write_bytes(p.read_bytes().replace(b'js_std_eval_binary(ctx, qjsc_repl, qjsc_repl_size, 0);',b'fprintf(stderr, "Interactive mode disabled");'))
    subprocess.run([clang,'--target=aarch64-linux-android29','-D_GNU_SOURCE','-DCONFIG_VERSION="2025-04-26"','-O2','-fPIE','-pie','-Wl,-z,max-page-size=16384','-Wl,--build-id=sha1','-s','-o','../libqjs.so','qjs.c','quickjs.c','libregexp.c','libunicode.c','quickjs-libc.c','cutils.c','dtoa.c','-lm','-ldl'],cwd=q,check=True)
    subprocess.run([jdk/'javac','--release','11','-encoding','UTF-8','-d','classes',*Path('jsoup/org').rglob('*.java'),*Path('jspecify/org').rglob('*.java')],check=True)
    subprocess.run([jdk/'jar','cf','jsoup-1.21.2.jar','-C','classes','org/jsoup','-C','jsoup','META-INF/jsoup/LICENSE'],check=True)
