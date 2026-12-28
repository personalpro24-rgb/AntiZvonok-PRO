param([string]$BackupKey)
$ErrorActionPreference='Stop'
$root=Join-Path $env:LOCALAPPDATA 'AntiZvonokPRO\signing'
New-Item -ItemType Directory -Force $root | Out-Null
$key=Join-Path $root 'antizvonok.p12'
$secret=Join-Path $root 'password.secrets'
if (!(Test-Path $key)) {
    if (!$BackupKey -or !(Test-Path $BackupKey -PathType Leaf)) { throw 'Provide -BackupKey with original antizvonok.p12.' }
    Copy-Item $BackupKey $key
}
$pass=Read-Host 'Password of ORIGINAL signing key' -AsSecureString
try {
    $env:ANTIZVONOK_STORE_PASSWORD=[System.Net.NetworkCredential]::new('', $pass).Password
    $tool=if($env:JAVA_HOME){Join-Path $env:JAVA_HOME 'bin\keytool.exe'}else{(Get-Command keytool.exe -ErrorAction Stop).Source}
    & $tool -list -keystore $key -storepass:env ANTIZVONOK_STORE_PASSWORD -alias antizvonok
    if($LASTEXITCODE -ne 0){throw 'Wrong key/password'}
    $pass | ConvertFrom-SecureString | Set-Content -Encoding ASCII $secret
} finally {Remove-Item Env:ANTIZVONOK_STORE_PASSWORD -ErrorAction SilentlyContinue}
