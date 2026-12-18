param([string]$Device="emulator-5586")
$ErrorActionPreference="Stop"
Set-Location "$PSScriptRoot\.."
$adb=(Resolve-Path ..\build\platform-tools\adb.exe).Path
$cache="$HOME\.gradle\caches"
$jar="$env:LOCALAPPDATA\Android\Sdk\platforms\android-36\android.jar"
$compiler=(Get-ChildItem "$cache\8.11.1\transforms\*\transformed\aapt2-*\aapt2.exe" | Select-Object -First 1).FullName
$repo="$cache\modules-2\files-2.1\com.android.tools.build"
$dex=(Get-ChildItem "$repo\builder\8.5.2\*\builder-8.5.2.jar"|Select-Object -First 1).FullName
$sig=(Get-ChildItem "$repo\apksig\8.5.2\*\apksig-8.5.2.jar"|Select-Object -First 1).FullName
New-Item -ItemType Directory -Force build/visitprobe/build,build/visitprobe/classes | Out-Null
Copy-Item PackageApp.java build/visitprobe
(Get-Content tests/ProbeManifest.xml -Raw).Replace('VoiceProbe','VisitProbe').Replace('studio.pawpal.probe','studio.pawpal.visitprobe') | Set-Content build/visitprobe/AndroidManifest.xml -Encoding ascii
Push-Location build/visitprobe
try{
& $compiler link -I $jar -o build/resources.apk --manifest AndroidManifest.xml
javac --release 8 -encoding UTF-8 -cp "$jar;../classes" -d classes ../../tests/VisitProbe.java
if($LASTEXITCODE){throw "compile failed"}
jar cf build/test.jar -C classes .
java -cp $dex com.android.tools.r8.D8 --min-api 28 --lib $jar --classpath ../source.jar --output build build/test.jar
jar uf build/resources.apk -C build classes.dex
java -cp $sig PackageApp.java "$HOME\.android\debug.keystore"
if($LASTEXITCODE){throw "sign failed"}
& $adb -s $Device install -r PawPal.apk
& $adb -s $Device shell am instrument -w studio.pawpal.visitprobe/studio.pawpal.offline.VisitProbe
}finally{Pop-Location}
