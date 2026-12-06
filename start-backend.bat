@echo off
title KisanSetu Backend Service
color 0A
echo ========================================================
echo       KisanSetu Agricultural Decision Support System
echo               Starting Spring Boot Backend
echo ========================================================
echo.
cd /d "%~dp0backend"

REM Check Java presence
where java >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] Java is not found in your PATH!
    echo Please install Java 8 or set JAVA_HOME.
    pause
    exit /b 1
)

echo Starting KisanSetu with Dev Profile (In-Memory Database + Auto-Seeding)...
echo Backend will be available at: http://localhost:8080/api/v1/health
echo Press Ctrl+C anytime to stop.
echo.

call mvnw.cmd spring-boot:run
pause

