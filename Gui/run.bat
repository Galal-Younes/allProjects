@echo off
REM ============================================================
REM  run.bat - كومبايل وتشغيل المشروع على ويندوز
REM  دبل كليك على الملف ده، أو شغّله من الـCommand Prompt
REM ============================================================
setlocal
cd /d "%~dp0"

set JAR=lib\mssql-jdbc-13.6.3.jre11.jar;lib\flatlaf-3.5.4.jar

where javac >nul 2>nul
if errorlevel 1 (
    echo.
    echo [خطأ] javac مش موجود. نزّل JDK 11 أو أحدث وحطه على الـPATH.
    echo.
    pause
    exit /b 1
)

if not exist out mkdir out

echo بيتم الكومبايل...
javac --release 11 -encoding UTF-8 -cp "%JAR%" -d out src\*.java
if errorlevel 1 (
    echo.
    echo [خطأ] الكومبايل فشل - اقرا الرسالة اللي فوق.
    pause
    exit /b 1
)

echo بيتم التشغيل...
java -cp "out;%JAR%" LoginFrame

if errorlevel 1 (
    echo.
    echo [خطأ] البرنامج وقف بخطأ - اقرا الرسالة اللي فوق.
    pause
)

endlocal
