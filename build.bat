@echo off
title LanMonitorFX -- Bien Dich Du An (Build)

cd /d "%~dp0"

echo ========================================================
echo   LanMonitorFX: Dong goi Du an JavaFX 21 qua Maven
echo ========================================================
echo.

call mvnw.cmd clean package -DskipTests

if errorlevel 1 (
    echo.
    echo [LOI] Qua trinh dong goi Maven that bai!
    pause
    exit /b 1
)

echo.
echo ========================================================
echo   [THANH CONG] Da dong goi xong tai target\LanMonitorFX.jar
echo ========================================================
pause
