@echo off
cd /d "%~dp0"
if not exist "out\client\ClientMain.class" (
    echo Compiling...
    javac -encoding UTF-8 -d out @sources.txt
    if errorlevel 1 (
        echo Compile failed.
        pause
        exit /b 1
    )
)
where javaw >nul 2>nul
if errorlevel 1 goto nojava
start "" javaw -cp out client.ClientMain
exit /b 0

:nojava
echo Java not found. Please install JDK 8 and add its bin folder to PATH.
pause
