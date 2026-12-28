$ErrorActionPreference = 'Stop'
$root = Join-Path $env:LOCALAPPDATA 'AntiZvonokPRO\signing'
$key = Join-Path $root 'antizvonok.p12'
$secret = Join-Path $root 'password.secrets'
New-Item -ItemType Directory -Force $root | Out-Null
if (Test-Path $key) {
    if (!(Test-Path $secret)) { throw "Signing key exists but password is missing. Restore password with Restore-Signing.ps1. Do not generate a new key." }
    Write-Host "Existing permanent signing key preserved: $key"
    exit 0
}
if (Test-Path $secret) { throw 'Password exists but key is missing. Restore key from backup; do not generate a new one.' }
$tool = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\keytool.exe' } else { (Get-Command keytool.exe -ErrorAction Stop).Source }
$pass = Read-Host 'Choose a permanent key password (at least 12 characters). SAVE IT in your password manager' -AsSecureString
$plain = [System.Net.NetworkCredential]::new('', $pass).Password
if ($plain.Length -lt 12) { throw 'Password is too short' }
try {
    $env:ANTIZVONOK_STORE_PASSWORD = $plain
    & $tool -genkeypair -storetype PKCS12 -keystore $key -storepass:env ANTIZVONOK_STORE_PASSWORD -alias antizvonok -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=AntiZvonok PRO,O=personalpro24'
    if ($LASTEXITCODE -ne 0) { throw 'keytool failed' }
    $pass | ConvertFrom-SecureString | Set-Content -Encoding ASCII $secret
    Write-Host "Permanent key created. Back up $key to independent storage and save its password separately."
    $backup = Read-Host 'Enter an existing backup folder (USB/external drive), or leave blank to do it later'
    if ($backup) {
        if (!(Test-Path $backup -PathType Container)) { throw 'Backup folder does not exist. Key is saved locally, make a manual backup.' }
        $dest = Join-Path $backup 'antizvonok.p12'
        if (Test-Path $dest) { throw 'Backup already exists; not overwriting it.' }
        Copy-Item $key $dest
        if ((Get-FileHash $key).Hash -ne (Get-FileHash $dest).Hash) { throw 'Backup mismatch' }
        Write-Host "Backup verified: $dest"
    }
} finally { Remove-Item Env:ANTIZVONOK_STORE_PASSWORD -ErrorAction SilentlyContinue; $plain=$null }
