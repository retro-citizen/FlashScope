param([Parameter(Mandatory=$true)][string]$Tools)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$env:JAVA_HOME=(Get-ChildItem $Tools -Directory -Filter 'jdk17*' | Select-Object -First 1).FullName
$env:Path="$env:JAVA_HOME\bin;$Tools\android-14;$env:Path"
$jar="$Tools\android-34\android.jar"
function Invoke-BuildStep($exe) {
    & $exe @args
    if ($LASTEXITCODE) {throw "$exe failed"}
}
New-Item -Type Directory -Force build,build\classes | Out-Null
Invoke-BuildStep aapt2.exe compile --dir res -o build\res.zip
Invoke-BuildStep aapt2.exe link --java build -I $jar -A assets --manifest AndroidManifest.xml -o build\app.apk build\res.zip
Invoke-BuildStep javac.exe -encoding UTF-8 --release 8 -classpath $jar -d build\classes Main.java V4.java build\local\flashscope\R.java
Invoke-BuildStep jar.exe cf build\app.jar -C build\classes .
Invoke-BuildStep d8.bat --lib $jar --min-api 26 --output build build\app.jar
Invoke-BuildStep jar.exe uf build\app.apk -C build classes.dex
Invoke-BuildStep zipalign.exe -f 4 build\app.apk build\aligned.apk
$key="$Tools\local-debug.jks"
if (!(Test-Path $key)) {
    Invoke-BuildStep keytool.exe -genkeypair -keystore $key -alias debug -storepass android -keypass android -keyalg RSA -validity 3650 -dname CN=FlashScopeDebug
}
Invoke-BuildStep apksigner.bat sign --ks $key --ks-pass pass:android --out FlashScope.apk build\aligned.apk
Invoke-BuildStep apksigner.bat verify --verbose FlashScope.apk
