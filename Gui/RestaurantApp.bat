@echo off
setlocal
cd /d "%~dp0"

REM ============================================================
REM  RestaurantApp.bat - one click launcher for RestaurantApp
REM
REM  Database password, in this order:
REM    1) the RESTAURANT_DB_PASSWORD environment variable
REM    2) %USERPROFILE%\restaurantapp_password.txt      <- easiest
REM    3) %USERPROFILE%\.restaurantapp_password
REM    4) %LOCALAPPDATA%\RestaurantApp\password.txt
REM    5) db-password.txt in this folder
REM    6) it asks you
REM  One line, the password only. Never put it in the repository.
REM
REM  It finds the JDK by itself, so javac does not have to be on the
REM  PATH: JAVA_HOME first, then the usual install folders.
REM ============================================================

if not defined RESTAURANT_DB_PASSWORD (
    if exist "%USERPROFILE%\restaurantapp_password.txt" (
        for /f "usebackq delims=" %%p in ("%USERPROFILE%\restaurantapp_password.txt") do set "RESTAURANT_DB_PASSWORD=%%p"
    )
)
if not defined RESTAURANT_DB_PASSWORD (
    if exist "%USERPROFILE%\.restaurantapp_password" (
        for /f "usebackq delims=" %%p in ("%USERPROFILE%\.restaurantapp_password") do set "RESTAURANT_DB_PASSWORD=%%p"
    )
)
if not defined RESTAURANT_DB_PASSWORD (
    if exist "%LOCALAPPDATA%\RestaurantApp\password.txt" (
        for /f "usebackq delims=" %%p in ("%LOCALAPPDATA%\RestaurantApp\password.txt") do set "RESTAURANT_DB_PASSWORD=%%p"
    )
)
if not defined RESTAURANT_DB_PASSWORD (
    if exist "%~dp0db-password.txt" (
        for /f "usebackq delims=" %%p in ("%~dp0db-password.txt") do set "RESTAURANT_DB_PASSWORD=%%p"
    )
)
if not defined RESTAURANT_DB_PASSWORD (
    echo.
    echo No saved database password found.
    echo To stop being asked, put the password on one line in:
    echo    %%USERPROFILE%%\restaurantapp_password.txt
    echo.
    set /p "RESTAURANT_DB_PASSWORD=Password for restaurant_app: "
)

set "JDK="
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" set "JDK=%JAVA_HOME%"

if not defined JDK for /d %%d in ("%ProgramFiles%\Java\jdk*")            do if exist "%%~d\bin\javac.exe" set "JDK=%%~d"
if not defined JDK for /d %%d in ("%ProgramFiles%\Eclipse Adoptium\jdk*") do if exist "%%~d\bin\javac.exe" set "JDK=%%~d"
if not defined JDK for /d %%d in ("%ProgramFiles%\Microsoft\jdk*")        do if exist "%%~d\bin\javac.exe" set "JDK=%%~d"
if not defined JDK for /d %%d in ("%ProgramFiles%\Amazon Corretto\jdk*")  do if exist "%%~d\bin\javac.exe" set "JDK=%%~d"
if not defined JDK for /d %%d in ("%ProgramFiles%\Zulu\zulu*")            do if exist "%%~d\bin\javac.exe" set "JDK=%%~d"
if not defined JDK for /d %%d in ("%ProgramFiles%\BellSoft\LibericaJDK*") do if exist "%%~d\bin\javac.exe" set "JDK=%%~d"
if not defined JDK for /d %%d in ("%LOCALAPPDATA%\Programs\Eclipse Adoptium\jdk*") do if exist "%%~d\bin\javac.exe" set "JDK=%%~d"
if not defined JDK for /d %%d in ("%USERPROFILE%\.jdks\*")               do if exist "%%~d\bin\javac.exe" set "JDK=%%~d"

if defined JDK set "PATH=%JDK%\bin;%PATH%"

where javac >nul 2>nul
if errorlevel 1 (
    echo.
    echo Could not find a JDK - javac.exe was not found.
    echo Install JDK 11 or newer, or set JAVA_HOME to the JDK folder.
    echo If you installed it through IntelliJ, look in %%USERPROFILE%%\.jdks
    echo.
    pause
    exit /b 1
)

set "JAR=lib\mssql-jdbc-13.6.3.jre11.jar;lib\flatlaf-3.5.4.jar"

echo Compiling...
if not exist out mkdir out
javac --release 11 -encoding UTF-8 -cp "%JAR%" -d out src\*.java
if errorlevel 1 (
    echo.
    echo Compilation failed - read the message above.
    pause
    exit /b 1
)

echo Starting RestaurantApp...
REM javaw = same JVM without a console window; this window closes by itself.
start "" javaw -cp "out;%JAR%" LoginFrame

endlocal
