@echo off
cd /d "%~dp0"
echo Compiling...
javac -encoding UTF-8 -d out @sources.txt
if errorlevel 1 goto fail
echo Build finished.
pause
exit /b 0

:fail
echo Build failed.
pause
