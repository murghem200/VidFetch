param([string]$Key="$PSScriptRoot\..\marsa.p12",[string]$Pass="$PSScriptRoot\..\key.txt")
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$env:Path="$env:JAVA_HOME\bin;$env:Path"
$bt="$env:ANDROID_HOME\build-tools\36.0.0"
$platform="$env:ANDROID_HOME\platforms\android-36\android.jar"
function Confirm-ToolResult { if ($LASTEXITCODE -ne 0){throw "Build failed ($LASTEXITCODE)"} }
New-Item -ItemType Directory -Force -Path build,build\classes,build\dex | Out-Null
& "$bt\aapt2.exe" compile --dir res -o build\res.zip
Confirm-ToolResult
& "$bt\aapt2.exe" link -I $platform --manifest AndroidManifest.xml -o build\base.apk --java build -A assets build\res.zip
Confirm-ToolResult
$jar=(Get-Item 'deps\jsoup*.jar').FullName
$src=(Get-ChildItem src -Recurse -Filter '*.java').FullName
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $platform -classpath "$jar;$bt\core-lambda-stubs.jar" -d build\classes build\app\marsa\R.java $src
Confirm-ToolResult
jar cf build\code.jar -C build\classes .
Confirm-ToolResult
& "$bt\d8.bat" --min-api 29 --lib $platform --output build\dex build\code.jar $jar
Confirm-ToolResult
jar uf build\base.apk -C build\dex classes.dex lib
Confirm-ToolResult
& "$bt\zipalign.exe" -f -p 4 build\base.apk build\aligned.apk
Confirm-ToolResult
& "$bt\apksigner.bat" sign --ks $Key --ks-pass "file:$Pass" --out build\Marsa.apk build\aligned.apk
Confirm-ToolResult
& "$bt\apksigner.bat" verify --verbose build\Marsa.apk
Confirm-ToolResult
