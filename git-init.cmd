@echo off
setlocal EnableExtensions
cd /d "%~dp0"

rem Avoid (x86) breaking "if (...)" blocks — expand once
set "PF86=%ProgramFiles(x86)%"

set "GIT="
if exist "%ProgramFiles%\Git\cmd\git.exe" set "GIT=%ProgramFiles%\Git\cmd\git.exe"
if not defined GIT if exist "%ProgramFiles%\Git\bin\git.exe" set "GIT=%ProgramFiles%\Git\bin\git.exe"
if not defined GIT if exist "%PF86%\Git\cmd\git.exe" set "GIT=%PF86%\Git\cmd\git.exe"
if not defined GIT if exist "%PF86%\Git\bin\git.exe" set "GIT=%PF86%\Git\bin\git.exe"
if not defined GIT if exist "%LocalAppData%\Programs\Git\cmd\git.exe" set "GIT=%LocalAppData%\Programs\Git\cmd\git.exe"
if not defined GIT if exist "%LocalAppData%\Programs\Git\bin\git.exe" set "GIT=%LocalAppData%\Programs\Git\bin\git.exe"
rem GitHub Desktop ships embedded Git (path contains app-x.y.z — changes on updates)
if not defined GIT (
  for /f "delims=" %%G in ('where /r "%LocalAppData%\GitHubDesktop" git.exe 2^>nul') do (
    set "GIT=%%G"
    goto :git_pick_done
  )
)
:git_pick_done
if not defined GIT (
  echo [ERROR] git.exe not found.
  echo Checked: Git for Windows under Program Files
  echo Checked: "%LocalAppData%\Programs\Git\..."
  echo Checked: "%LocalAppData%\GitHubDesktop\..." ^(embedded Git from GitHub Desktop^)
  echo.
  echo Install Git for Windows OR GitHub Desktop: https://desktop.github.com/
  pause
  exit /b 1
)

echo Using: %GIT%
echo.

if not exist ".git" (
  "%GIT%" init -b main
  if errorlevel 1 goto :fail
)

"%GIT%" add -A
"%GIT%" status --short

"%GIT%" -c user.name=BarRa -c user.email=barra@local.dev commit -m "BarRa v0.2: Baro/Alt filters, i18n, settings submenus, Baro limiter"
if errorlevel 1 echo Note: commit skipped or failed ^(e.g. nothing to commit^).

"%GIT%" tag -l "v0.2.0" 2>nul | findstr /x "v0.2.0" >nul
if errorlevel 1 (
  "%GIT%" -c user.name=BarRa -c user.email=barra@local.dev tag -a v0.2.0 -m "Milestone: filters, i18n, Baro limiter"
  if errorlevel 1 echo Tag step failed ^(maybe no commit yet^).
) else (
  echo Tag v0.2.0 already exists.
)

echo.
"%GIT%" log -1 --oneline 2>nul
echo.
echo Optional PATH: "%ProgramFiles%\Git\cmd" OR use Git from GitHub Desktop ^(this script finds it^).
echo.
pause
exit /b 0

:fail
echo Command failed.
pause
exit /b 1
