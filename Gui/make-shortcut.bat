@echo off
chcp 65001 >nul
REM ============================================================
REM  make-shortcut.bat - puts a RestaurantApp shortcut on the Desktop
REM  Double click it once. It uses restaurant.ico as the icon.
REM ============================================================
setlocal
cd /d "%~dp0"

set "TARGET=%~dp0RestaurantApp.bat"
set "ICON=%~dp0restaurant.ico"

if not exist "%TARGET%" (
    echo RestaurantApp.bat is not in this folder. Put both files together.
    pause
    exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -Command "$d=[Environment]::GetFolderPath('Desktop'); $w=New-Object -ComObject WScript.Shell; $s=$w.CreateShortcut((Join-Path $d 'RestaurantApp.lnk')); $s.TargetPath='%TARGET%'; $s.WorkingDirectory='%~dp0'; $s.IconLocation='%ICON%'; $s.Description='Restaurant Management System'; $s.Save()"

if errorlevel 1 (
    echo Could not create the shortcut.
    pause
    exit /b 1
)

echo Done. RestaurantApp is now on your Desktop.
pause
endlocal
