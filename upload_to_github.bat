@echo off
setlocal EnableExtensions
cd /d "%~dp0" || exit /b 1

echo ============================================================
echo  DRAGONFALL - SAFE GIT COMMIT AND PUSH
echo ============================================================

where git >nul 2>nul
if errorlevel 1 (
    echo Git was not found. Attempting to install Git for Windows...
    where winget >nul 2>nul
    if errorlevel 1 goto no_git
    winget install -e --id Git.Git --accept-source-agreements --accept-package-agreements --silent
    if exist "%ProgramFiles%\Git\cmd\git.exe" set "PATH=%ProgramFiles%\Git\cmd;%ProgramFiles%\Git\bin;%PATH%"
    where git >nul 2>nul
    if errorlevel 1 goto no_git
)

if not exist ".git" (
    echo Initializing a Git repository...
    git init
    if errorlevel 1 goto git_failed
)

for /f "delims=" %%N in ('git config user.name 2^>nul') do set "GIT_NAME=%%N"
if not defined GIT_NAME call :configure_name
if errorlevel 1 goto missing_identity
for /f "delims=" %%E in ('git config user.email 2^>nul') do set "GIT_EMAIL=%%E"
if not defined GIT_EMAIL call :configure_email
if errorlevel 1 goto missing_identity

for /f "delims=" %%U in ('git remote get-url origin 2^>nul') do set "REMOTE_URL=%%U"
if not defined REMOTE_URL call :configure_remote
if errorlevel 1 goto git_failed
if not defined REMOTE_URL goto skipped
git remote get-url origin >nul 2>nul
if errorlevel 1 (
    git remote add origin "%REMOTE_URL%"
    if errorlevel 1 goto git_failed
)

echo.
echo Staging project files (build outputs and local secrets are ignored)...
git add -A
if errorlevel 1 goto git_failed

git diff --cached --quiet
if errorlevel 2 goto git_failed
if errorlevel 1 (
    git commit -m "Dragonfall update"
    if errorlevel 1 goto git_failed
) else (
    echo No new changes to commit.
)

git branch -M main
if errorlevel 1 goto git_failed

echo.
echo Pushing branch main to the configured remote...
git push -u origin main
if errorlevel 1 goto push_failed

echo.
echo GitHub sync complete. Open the repository Actions tab to view the build workflow.
if not defined DRAGONFALL_FROM_BUILD pause
exit /b 0

:configure_name
set /p "GIT_NAME=Git commit name: "
if not defined GIT_NAME exit /b 1
git config user.name "%GIT_NAME%"
exit /b %errorlevel%

:configure_email
set /p "GIT_EMAIL=Git commit email: "
if not defined GIT_EMAIL exit /b 1
git config user.email "%GIT_EMAIL%"
exit /b %errorlevel%

:configure_remote
echo.
echo First run only: paste the URL of an empty GitHub repository.
echo Example: https://github.com/your-account/Dragonfall.git
set /p "REMOTE_URL=Repository URL (Enter to build without uploading): "
if not defined REMOTE_URL exit /b 0
exit /b 0

:skipped
echo No remote URL supplied. The local build/repository was left intact; GitHub upload was skipped.
if not defined DRAGONFALL_FROM_BUILD pause
exit /b 0

:no_git
echo Git could not be installed automatically. Install Git from https://git-scm.com/download/win and run this again.
if not defined DRAGONFALL_FROM_BUILD pause
exit /b 1

:missing_identity
echo A Git username and email are required to create commits. Re-run and enter both values.
if not defined DRAGONFALL_FROM_BUILD pause
exit /b 1

:push_failed
echo Push failed. No force-push was attempted, so existing remote history was not overwritten.
echo Check the repository URL, GitHub permissions, and whether the remote repository is empty.
if not defined DRAGONFALL_FROM_BUILD pause
exit /b 1

:git_failed
echo Git operation failed. Check the message above and your repository configuration.
if not defined DRAGONFALL_FROM_BUILD pause
exit /b 1
