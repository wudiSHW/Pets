$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$cache="$HOME\.gradle\caches"
$jar="$env:LOCALAPPDATA\Android\Sdk\platforms\android-36\android.jar"
$compiler=(Get-ChildItem "$cache\8.11.1\transforms\*\transformed\aapt2-*\aapt2.exe" | Select-Object -First 1).FullName
$repo="$cache\modules-2\files-2.1\com.android.tools.build"
$dex=(Get-ChildItem "$repo\builder\8.5.2\*\builder-8.5.2.jar"|Select-Object -First 1).FullName
$sig=(Get-ChildItem "$repo\apksig\8.5.2\*\apksig-8.5.2.jar"|Select-Object -First 1).FullName
function Assert-ToolSuccess { if ($LASTEXITCODE -ne 0) {throw "build error $LASTEXITCODE"} }
New-Item -ItemType Directory -Force build,build/gen,build/dex,build/classes,build/lib | Out-Null
$jars=@()
foreach ($dep in (Get-ChildItem -LiteralPath deps -Filter *.aar)) {
    $target=New-Item -ItemType Directory -Force ("build/aar/"+$dep.BaseName)
    Push-Location $target.FullName
    try { jar xf $dep.FullName classes.jar jni; Assert-ToolSuccess } finally { Pop-Location }
    $jars+=Join-Path $target.FullName "classes.jar"
    foreach ($abi in "arm64-v8a","armeabi-v7a","x86_64","x86") {
        $native=Join-Path $target.FullName "jni/$abi"
        if (Test-Path $native) { Copy-Item -LiteralPath $native -Destination build/lib -Recurse -Force }
    }
}
& $compiler compile --dir res -o build/res.zip
Assert-ToolSuccess
$manifest=[IO.File]::ReadAllText("$PWD\AndroidManifest.xml").Replace('<manifest ', '<manifest package="studio.pawpal.offline" ')
[IO.File]::WriteAllText("$PWD\build\AndroidManifest.xml",$manifest)
& $compiler link -I $jar -o build/resources.apk --manifest build/AndroidManifest.xml --java build/gen build/res.zip
Assert-ToolSuccess
$sources=(Get-ChildItem src,build/gen -Filter *.java -Recurse).FullName
javac '-J-Duser.language=en' --release 8 -Xlint:-options -encoding UTF-8 -cp "$jar;$($jars -join ';')" -d build/classes $sources
Assert-ToolSuccess
jar cf build/source.jar -C build/classes .
Assert-ToolSuccess
java -cp $dex com.android.tools.r8.D8 --min-api 28 --lib $jar --output build/dex build/source.jar $jars
Assert-ToolSuccess
# JDK jar uses Android's forward-slash paths for nested assets on Windows.
jar uf build/resources.apk -C build/dex classes.dex -C build lib -C . assets
Assert-ToolSuccess
if (!(jar tf build/resources.apk | Select-String '^assets/voice/mandarin.zip$')) { throw 'Missing bundled speech model' }
java -cp $sig PackageApp.java "$HOME\.android\debug.keystore"
Assert-ToolSuccess
& $compiler dump badging PawPal.apk | Select-Object -First 12
