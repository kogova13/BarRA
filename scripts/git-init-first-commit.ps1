# First-time Git setup + initial commit + tag.
# Run:  pwsh .\scripts\git-init-first-commit.ps1
# From: C:\ProB\BarRa
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

function Resolve-GitExe {
    $cmd = Get-Command git -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }

    $candidates = @(
        Join-Path $env:ProgramFiles "Git\cmd\git.exe"
        Join-Path $env:ProgramFiles "Git\bin\git.exe"
        Join-Path ${env:ProgramFiles(x86)} "Git\cmd\git.exe"
        Join-Path $env:LOCALAPPDATA "Programs\Git\cmd\git.exe"
        Join-Path $env:LOCALAPPDATA "Programs\Git\bin\git.exe"
    )
    foreach ($p in $candidates) {
        if ($p -and (Test-Path -LiteralPath $p)) { return $p }
    }
    $ghd = Join-Path $env:LOCALAPPDATA "GitHubDesktop"
    if (Test-Path -LiteralPath $ghd) {
        $ghGit = & where.exe /r $ghd git.exe 2>$null | Select-Object -First 1
        if ($ghGit) { return $ghGit.Trim() }
    }
    return $null
}

$git = Resolve-GitExe
if (-not $git) {
    Write-Host "Git not found in PATH or standard install folders." -ForegroundColor Red
    Write-Host "Install: https://git-scm.com/download/win — then close and reopen the terminal." -ForegroundColor Yellow
    Write-Host "Or add Git\cmd to PATH and run this script again." -ForegroundColor Yellow
    exit 1
}
Write-Host "Using Git: $git" -ForegroundColor DarkGray

$name = if ($env:GitAuthorName) { $env:GitAuthorName } else { "BarRa" }
$email = if ($env:GitAuthorEmail) { $env:GitAuthorEmail } else { "barra@local.dev" }

if (-not (Test-Path .git)) {
    & $git init -b main
    Write-Host "Initialized empty Git repository in $root (branch main)" -ForegroundColor Green
}

& $git add -A
$status = & $git status --porcelain
if (-not $status) {
    Write-Host "Nothing to commit (working tree clean)." -ForegroundColor Yellow
    exit 0
}

$tag = "v0.2.0"
$msg = "BarRa v0.2: Baro/Alt filters, i18n (en/ru/fr/es), settings submenus, Baro slope+stationary gate"

& $git -c "user.name=$name" -c "user.email=$email" commit -m "$msg"
Write-Host "Committed as $name <$email> (override with `$env:GitAuthorName / `$env:GitAuthorEmail)" -ForegroundColor Cyan

$existing = & $git tag -l $tag
if ($existing) {
    Write-Host "Tag $tag already exists; skip tagging." -ForegroundColor Yellow
} else {
    & $git -c "user.name=$name" -c "user.email=$email" tag -a $tag -m "Milestone: filters, i18n, Baro limiter"
    Write-Host "Created annotated tag $tag" -ForegroundColor Green
}

Write-Host ""
Write-Host "Useful next commands:" -ForegroundColor Cyan
Write-Host "  git log -1 --oneline"
Write-Host "  git show $tag"
Write-Host "  git remote add origin <url> && git push -u origin main --tags"
