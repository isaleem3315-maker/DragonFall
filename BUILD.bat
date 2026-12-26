@echo off
setlocal EnableExtensions
cd /d "%~dp0" || exit /b 1

echo ============================================================
echo  DRAGONFALL - BUILD AND GITHUB SYNC
echo ============================================================

call :findjdk
if not defined JDK (
    echo Java 25 was not found. Attempting to install Temurin JDK 25...
    where winget >nul 2>nul
    if errorlevel 1 (
        echo winget is unavailable. Install JDK 25 from https://adoptium.net/ then run BUILD.bat again.
        pause
        exit /b 1
    ) else (
        winget install -e --id EclipseAdoptium.Temurin.25.JDK --accept-source-agreements --accept-package-agreements --silent
        call :findjdk
    )
)
if not defined JDK (
    echo Java 25 is still not available. Install JDK 25 from https://adoptium.net/ and try again.
    pause
    exit /b 1
)

set "JAVA_HOME=%JDK%"
set "PATH=%JAVA_HOME%\bin;%PATH%"
echo Using JDK: %JAVA_HOME%
echo.
echo Building the mod. The first run downloads Minecraft and Fabric dependencies.
call gradlew.bat clean build --no-daemon --stacktrace > build_log.txt 2>&1
if errorlevel 1 goto build_failed

if not exist OUTPUT mkdir OUTPUT
del /q "OUTPUT\*.jar" >nul 2>nul
set "JAR_COUNT=0"
for %%F in ("build\libs\*.jar") do (
    if exist "%%~fF" (
        echo %%~nxF | findstr /i /c:"sources" /c:"-dev.jar" >nul
        if errorlevel 1 (
            copy /y "%%~fF" "OUTPUT" >nul
            if not errorlevel 1 set /a JAR_COUNT+=1
        )
    )
)
if "%JAR_COUNT%"=="0" (
    echo The build completed but no distributable JAR was found in build\libs.
    echo Check build_log.txt for details.
    start "" notepad.exe "%CD%\build_log.txt"
    pause
    exit /b 1
)

echo.
echo BUILD SUCCESSFUL. Distributable JAR(s) copied to OUTPUT\.
start "" "%CD%\OUTPUT"

if /i "%DRAGONFALL_SKIP_PUSH%"=="1" (
    echo GitHub sync skipped because DRAGONFALL_SKIP_PUSH=1.
    pause
    exit /b 0
)
set "DRAGONFALL_FROM_BUILD=1"
call upload_to_github.bat
if errorlevel 1 (
    echo.
    echo The mod built successfully, but GitHub sync did not complete.
    pause
    exit /b 2
)
pause
exit /b 0

:build_failed
echo.
echo BUILD FAILED. The full error log is in build_log.txt.
start "" notepad.exe "%CD%\build_log.txt"
pause
exit /b 1

:findjdk
set "JDK="
if defined JAVA_HOME call :acceptjdk "%JAVA_HOME%"
if defined JDK exit /b 0
for /f "delims=" %%J in ('where javac 2^>nul') do (
    for %%P in ("%%~dpJ..") do call :acceptjdk "%%~fP"
    if defined JDK exit /b 0
)
for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\jdk-25*" "%ProgramFiles%\Java\jdk-25*" "%ProgramFiles%\Microsoft\jdk-25*" "%LOCALAPPDATA%\Programs\Eclipse Adoptium\jdk-25*") do (
    if exist "%%~fD\bin\javac.exe" call :acceptjdk "%%~fD"
    if defined JDK exit /b 0
)
exit /b 0

:acceptjdk
if exist "%~1\bin\javac.exe" (
    "%~1\bin\javac.exe" -version 2>&1 | findstr /b /c:"javac 25" >nul
    if not errorlevel 1 set "JDK=%~1"
)
exit /b 0
