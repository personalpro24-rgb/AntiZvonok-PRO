$ErrorActionPreference='Stop'
$arguments=@($args)
$gradle=Get-Command gradle.bat -ErrorAction SilentlyContinue
if ($gradle) {$exe=$gradle.Source} else {
    $base=Join-Path $env:LOCALAPPDATA 'AntiZvonokPRO\gradle'
    $exe=Join-Path $base 'gradle-8.9\bin\gradle.bat'
    if (!(Test-Path $exe)) {
        New-Item -ItemType Directory -Force $base | Out-Null
        $zip=Join-Path $base 'gradle-8.9-bin.zip'
        $sha=Join-Path $base 'gradle-8.9-bin.zip.sha256'
        Invoke-WebRequest 'https://services.gradle.org/distributions/gradle-8.9-bin.zip.sha256' -OutFile $sha
        Invoke-WebRequest 'https://services.gradle.org/distributions/gradle-8.9-bin.zip' -OutFile $zip
        $expected=(Get-Content $sha -Raw).Trim().Split(' ')[0]
        if ((Get-FileHash $zip -Algorithm SHA256).Hash -ne $expected) { throw 'Gradle SHA256 mismatch' }
        Expand-Archive $zip $base -Force
        Remove-Item $zip,$sha
    }
}
$root=Join-Path $env:LOCALAPPDATA 'AntiZvonokPRO\signing'
$key=Join-Path $root 'antizvonok.p12'
$secret=Join-Path $root 'password.secrets'
try{
    if ((Test-Path $key) -and (Test-Path $secret)) {
        $pass=(Get-Content $secret -Raw).Trim() | ConvertTo-SecureString
        $env:ANTIZVONOK_KEYSTORE=$key
        $env:ANTIZVONOK_STORE_PASSWORD=[System.Net.NetworkCredential]::new('', $pass).Password
        $env:ANTIZVONOK_KEY_PASSWORD=$env:ANTIZVONOK_STORE_PASSWORD
        $env:ANTIZVONOK_KEY_ALIAS='antizvonok'
    }
    Push-Location $PSScriptRoot
    try { & $exe @arguments; $exit=$LASTEXITCODE } finally { Pop-Location }
} finally {
    foreach($name in @('ANTIZVONOK_KEYSTORE','ANTIZVONOK_STORE_PASSWORD','ANTIZVONOK_KEY_PASSWORD','ANTIZVONOK_KEY_ALIAS')){Remove-Item "Env:$name" -ErrorAction SilentlyContinue}
}
exit $exit
