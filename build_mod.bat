@echo off
setlocal
cd /d "%~dp0"

where java >nul 2>&1
if errorlevel 1 (
    echo.
    echo ERROR: Java was not found in PATH.
    echo Install JDK 21 and try again.
    echo.
    pause
    exit /b 1
)

echo.
echo Building Jobs+ Requirement Tooltips...
call gradlew.bat build
if errorlevel 1 (
    echo.
    echo BUILD FAILED.
    echo.
    pause
    exit /b 1
)

echo.
echo BUILD COMPLETE
echo Output directory:
echo %CD%\build\libs\
echo.
pause
