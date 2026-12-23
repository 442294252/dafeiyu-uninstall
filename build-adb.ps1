param(
    [string]$Sdk = $(if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { 'C:\Android\sdk' }),
    [string]$OutDir = (Join-Path $PSScriptRoot 'dist'),
    [string]$Keystore = (Join-Path $PSScriptRoot 'tools\keepuninstall-adb.keystore'),
    [string]$KeyAlias = 'deiyu-adb'
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$manifestSource = Join-Path $root 'AndroidManifest-adb.xml'
$res = Join-Path $root 'res'
$src = Join-Path $root 'src\com\deiyu\ahri'
$build = Join-Path $root 'build\adb'

$buildTools = Get-ChildItem (Join-Path $Sdk 'build-tools') -Directory |
    Where-Object { Test-Path (Join-Path $_.FullName 'aapt.exe') } |
    Sort-Object Name -Descending | Select-Object -First 1
if (-not $buildTools) { throw "Android build-tools not found under $Sdk" }
$platform = Join-Path $Sdk 'platforms\android-35'
if (-not (Test-Path (Join-Path $platform 'android.jar'))) {
    $platformDir = Get-ChildItem (Join-Path $Sdk 'platforms') -Directory |
        Where-Object { Test-Path (Join-Path $_.FullName 'android.jar') } |
        Sort-Object Name -Descending | Select-Object -First 1
    if (-not $platformDir) { throw "android.jar not found under $Sdk\platforms" }
    $platform = $platformDir.FullName
}
$androidJar = Join-Path $platform 'android.jar'
$aapt = Join-Path $buildTools.FullName 'aapt.exe'
$d8 = Join-Path $buildTools.FullName 'd8.bat'
$zipalign = Join-Path $buildTools.FullName 'zipalign.exe'
$apksigner = Join-Path $buildTools.FullName 'apksigner.bat'
$javac = (Get-Command javac.exe -ErrorAction Stop).Source

$shizukuDir = Join-Path $root 'tools\shizuku'
$shizukuLibs = @()
foreach ($name in @('api', 'provider', 'aidl', 'shared')) {
    $jar = Join-Path $shizukuDir "$name\classes.jar"
    if (-not (Test-Path $jar)) { throw "Missing Shizuku dependency: $jar (extract the 13.1.5 AAR first)" }
    $shizukuLibs += $jar
}
$annotationJar = Join-Path $shizukuDir 'annotation-1.3.0.jar'
if (-not (Test-Path $annotationJar)) { throw "Missing dependency: $annotationJar" }
$shizukuLibs += $annotationJar

if (Test-Path $build) { Remove-Item -Recurse -Force $build }
$gen = Join-Path $build 'gen'
$classes = Join-Path $build 'classes'
$dex = Join-Path $build 'dex'
New-Item -ItemType Directory -Force -Path $gen, $classes, $dex | Out-Null
$manifest = Join-Path $build 'AndroidManifest.xml'
Copy-Item -LiteralPath $manifestSource -Destination $manifest -Force

& $aapt package -f -m -J $gen -M $manifest -S $res -I $androidJar --custom-package com.deiyu.ahri
if ($LASTEXITCODE -ne 0) { throw 'aapt R.java generation failed' }

$classPath = $shizukuLibs -join ';'
& $javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options `
    -bootclasspath $androidJar -classpath $classPath -d $classes `
    (Join-Path $gen 'com\deiyu\ahri\R.java') (Join-Path $src 'MainActivity.java')
if ($LASTEXITCODE -ne 0) { throw 'javac failed' }

$appJar = Join-Path $build 'app-classes.jar'
& jar cf $appJar -C $classes .
if ($LASTEXITCODE -ne 0) { throw 'jar failed' }
$d8Inputs = @($appJar) + $shizukuLibs
& $d8 --lib $androidJar --min-api 24 --output $dex @d8Inputs
if ($LASTEXITCODE -ne 0) { throw 'd8 failed' }

$baseApk = Join-Path $build 'base.apk'
& $aapt package -f -M $manifest -S $res -I $androidJar -F $baseApk
if ($LASTEXITCODE -ne 0) { throw 'aapt package failed' }

$dexFiles = Get-ChildItem $dex -Filter '*.dex' | Sort-Object Name
foreach ($f in $dexFiles) { Copy-Item -LiteralPath $f.FullName -Destination (Join-Path $build $f.Name) -Force }
Push-Location $build
try {
    foreach ($f in $dexFiles) {
        & $aapt add $baseApk $f.Name
        if ($LASTEXITCODE -ne 0) { throw "aapt add $($f.Name) failed" }
    }
} finally {
    Pop-Location
}

$aligned = Join-Path $build 'aligned.apk'
& $zipalign -f -p 4 $baseApk $aligned
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed' }

if (-not (Test-Path $Keystore)) { throw "Keystore not found: $Keystore" }
if (-not $env:KEYSTORE_PASS) { throw 'Set KEYSTORE_PASS before building' }
if (-not $env:KEY_PASS) { $env:KEY_PASS = $env:KEYSTORE_PASS }
if (-not (Test-Path $OutDir)) { New-Item -ItemType Directory -Force -Path $OutDir | Out-Null }
$out = Join-Path $OutDir 'dafeiyu-uninstall-adb-1.6.apk'

& $apksigner sign --ks $Keystore --ks-key-alias $KeyAlias `
    --ks-pass 'env:KEYSTORE_PASS' --key-pass 'env:KEY_PASS' `
    --out $out $aligned
if ($LASTEXITCODE -ne 0) { throw 'apksigner sign failed' }
& $apksigner verify --verbose --print-certs $out
if ($LASTEXITCODE -ne 0) { throw 'apksigner verify failed' }
Write-Host "Built: $out"
