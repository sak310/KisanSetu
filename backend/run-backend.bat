@echo off
setlocal
cd /d "%~dp0"
echo =========================================================
echo  KisanSetu Spring Boot Backend (Farmer Platform)
echo  Port: 8080 ^| Profiles: Dev H2 (default) / MySQL
echo =========================================================

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0ensure-port.ps1" -Port 8080 -AllowHealthyRunning
set "PORT_EXIT=%ERRORLEVEL%"
if %PORT_EXIT% EQU 99 (
    echo [INFO] KisanSetu backend is already running and healthy on port 8080.
    exit /b 0
)
if %PORT_EXIT% NEQ 0 (
    pause
    exit /b 1
)

java -version >nul 2>&1
if %ERRORLEVEL% NEQ 0 (
    echo [ERROR] Java 8 or higher is required. Please install Java JDK.
    pause
    exit /b 1
)

if exist "%~dp0mvnw.cmd" goto useWrapper
where mvn >nul 2>nul
if %ERRORLEVEL% NEQ 0 goto noMaven
echo [INFO] Running with Maven...
mvn spring-boot:run
set "MVN_EXIT=%ERRORLEVEL%"
goto checkExit

:useWrapper
echo [INFO] Starting via Maven Wrapper...
call "%~dp0mvnw.cmd" spring-boot:run
set "MVN_EXIT=%ERRORLEVEL%"
goto checkExit

:noMaven
echo [NOTICE] Maven Wrapper and system Maven not found.
pause
exit /b 1

:checkExit
if %MVN_EXIT% NEQ 0 (
    echo [ERROR] KisanSetu backend exited with code %MVN_EXIT%. Inspect Spring Boot errors above.
    pause
    exit /b %MVN_EXIT%
)
endlocal
