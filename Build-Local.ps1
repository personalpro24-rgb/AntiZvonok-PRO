$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
& powershell.exe -NoProfile -ExecutionPolicy Bypass -File "$PSScriptRoot\Setup-Signing.ps1"
if($LASTEXITCODE -ne 0){throw 'Signing setup failed'}
& "$PSScriptRoot\gradlew.bat" --no-daemon clean assembleRelease verifyRules
if($LASTEXITCODE -ne 0){throw 'Build failed; no release published'}
$apk=Join-Path $PSScriptRoot 'app\build\outputs\apk\release\app-release.apk'
if(!(Test-Path $apk)){throw 'Signed APK not found'}
$sdk=if($env:ANDROID_SDK_ROOT){$env:ANDROID_SDK_ROOT}elseif($env:ANDROID_HOME){$env:ANDROID_HOME}else{Join-Path $env:LOCALAPPDATA 'Android\Sdk'}
$tools=Get-ChildItem (Join-Path $sdk 'build-tools') -Directory | Sort-Object Name -Descending | Where-Object {Test-Path (Join-Path $_.FullName 'apksigner.bat')} | Select-Object -First 1
if(!$tools){throw 'Android SDK build-tools / apksigner missing'}
& (Join-Path $tools.FullName 'apksigner.bat') verify --verbose --print-certs $apk
if($LASTEXITCODE -ne 0){throw 'APK signature verification failed'}
New-Item -ItemType Directory -Force dist | Out-Null
Copy-Item $apk 'dist\AntiZvonok-PRO.apk' -Force
Write-Host "Verified APK: $PSScriptRoot\dist\AntiZvonok-PRO.apk"
