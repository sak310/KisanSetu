@echo off
setlocal
echo =========================================================
echo  KisanSetu Spring Boot Backend (Farmer Platform)
echo  Port: 8080 | Database: MySQL (Fallback H2)
echo =========================================================

REM Check Java version
java -version
if %ERRORLEVEL% NEQ 0 (
    echo [ERROR] Java 8 or higher is required. Please install Java JDK.
    pause
    exit /b 1
)

REM Run via Maven if installed, or via Maven wrapper
where mvn >nul 2>nul
if %ERRORLEVEL% EQU 0 (
    echo [INFO] Running with Maven...
    mvn spring-boot:run
) else if exist "%~dp0mvnw.cmd" (
    echo [INFO] Running with Maven Wrapper...
    call "%~dp0mvnw.cmd" spring-boot:run
) else (
    echo [NOTICE] Maven is not installed in system PATH.
    echo Please install Apache Maven 3.8+ or run through your IDE (IntelliJ / Eclipse / VS Code).
    pause
)
endlocal

