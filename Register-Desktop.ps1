$ErrorActionPreference='Stop'
$root=Join-Path $env:LOCALAPPDATA 'AntiZvonokPRO\signing'
$key=Join-Path $root 'antizvonok.p12'
$secret=Join-Path $root 'password.secrets'
$desktop=Join-Path $env:LOCALAPPDATA 'GitHubPRO-Desktop'
$baseline=Join-Path $root 'baseline-1.0.apk'
$cfg=Join-Path $desktop 'signing-personalpro24-rgb@AntiZvonok-PRO.json'
if(!(Test-Path $desktop -PathType Container)){throw 'GitHub PRO Desktop not installed'}
if(!(Test-Path $key -PathType Leaf) -or !(Test-Path $secret -PathType Leaf)){throw 'Existing key or password not found. Do not generate a new key.'}
if(Test-Path $cfg){throw 'Signing config already exists. Not replaced.'}
if(!(Test-Path $baseline)){
    $source=Join-Path $PSScriptRoot 'dist\AntiZvonok-PRO.apk'
    if(!(Test-Path $source -PathType Leaf)){throw 'Copy original signed 1.0 APK to dist first.'}
    $sdk='D:\Android\Sdk'
    $tool=Get-ChildItem (Join-Path $sdk 'build-tools') -Directory | Sort-Object Name -Descending | Where-Object {Test-Path (Join-Path $_.FullName 'aapt.exe')} | Select-Object -First 1
    if(!$tool){throw 'aapt not found'}
    $badging=& (Join-Path $tool.FullName 'aapt.exe') dump badging $source
    if($LASTEXITCODE -ne 0 -or ($badging -join "`n") -notmatch "package: name='ru.personalpro24.antizvonok' versionCode='1' versionName='1.0'"){throw 'Original version 1.0 required'}
    Copy-Item -LiteralPath $source -Destination $baseline
}
$encrypted=(Get-Content -LiteralPath $secret -Raw).Trim()
$secure=$encrypted | ConvertTo-SecureString
$secure.Dispose()
@{repo='personalpro24-rgb/AntiZvonok-PRO';keystore=$key;previous=$baseline;alias='antizvonok';password=$encrypted;keyPassword=$encrypted} | ConvertTo-Json | Set-Content -LiteralPath $cfg -Encoding UTF8
Write-Host 'Existing key registered. Desktop verifies certificate against original APK before building.' -ForegroundColor Green
