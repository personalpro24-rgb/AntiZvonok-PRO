$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
if ((Read-Host 'Only after installing and testing the APK, type YES to publish') -cne 'YES') { throw 'Cancelled' }
$repo='personalpro24-rgb/AntiZvonok-PRO'
$tag='v3.2'
if(!(Get-Command gh -ErrorAction SilentlyContinue)){throw 'Install GitHub CLI (gh) on the PC, or publish through GitHub PRO Desktop.'}
$account=(& gh api user --jq '.login')
if($LASTEXITCODE -ne 0 -or $account -ne 'personalpro24-rgb'){throw 'Sign into GitHub CLI as personalpro24-rgb first (gh auth login).'}
& powershell.exe -NoProfile -ExecutionPolicy Bypass -File "$PSScriptRoot\Build-Local.ps1"
if($LASTEXITCODE -ne 0){throw 'Build failed'}
& gh repo view $repo --json nameWithOwner 2>$null
if($LASTEXITCODE -ne 0){
    $confirm=Read-Host "Create public repo $repo for APK updates? Type YES"
    if($confirm -ne 'YES'){throw 'Cancelled'}
    & gh repo create $repo --public --description 'Android incoming call screening, local Windows builds'
    if($LASTEXITCODE -ne 0){throw 'Repository creation failed'}
}
& gh release view $tag --repo $repo 2>$null
if($LASTEXITCODE -eq 0){throw 'This version already exists; do not overwrite it. Increment version first.'}
if(!(Test-Path .git)){& git init -b main;if($LASTEXITCODE -ne 0){throw 'git init failed'}}
$remote=(& git remote get-url origin 2>$null)
if($LASTEXITCODE -ne 0){& git remote add origin "https://github.com/$repo.git";if($LASTEXITCODE -ne 0){throw 'git remote failed'}}
elseif($remote -ne "https://github.com/$repo.git" -and $remote -ne "https://github.com/$repo"){throw 'Unexpected git remote'}
& gh auth setup-git
if($LASTEXITCODE -ne 0){throw 'Git authentication failed'}
& git add --all
if($LASTEXITCODE -ne 0){throw 'git add failed'}
& git diff --cached --quiet
if($LASTEXITCODE -eq 1){& git commit -m 'AntiZvonok PRO 3.2';if($LASTEXITCODE -ne 0){throw 'Commit failed'}}
& git push -u origin HEAD:release/3.2
if($LASTEXITCODE -ne 0){throw 'Push refused. Existing remote history must be merged manually, never force push.'}
& gh release create $tag 'dist/AntiZvonok-PRO.apk' --repo $repo --target release/3.2 --title 'АнтиЗвонок PRO 3.2' --notes 'Local Windows build. No GitHub Actions.'
if($LASTEXITCODE -ne 0){throw 'Release creation failed'}
