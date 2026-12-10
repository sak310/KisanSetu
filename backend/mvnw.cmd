@REM ----------------------------------------------------------------------------
@REM Maven Wrapper Script for Windows
@REM ----------------------------------------------------------------------------
@echo off
setlocal

if exist "C:\Program Files (x86)\Java\jdk1.8.0_202" (
    set "JAVA_HOME=C:\Program Files (x86)\Java\jdk1.8.0_202"
    set "PATH=C:\Program Files (x86)\Java\jdk1.8.0_202\bin;%PATH%"
)

set "DIR=%~dp0"
set "BASE_DIR=%DIR:~0,-1%"

REM Automatically guard port 8080 (or SERVER_PORT) whenever spring-boot:run is invoked directly
echo %* | findstr /i "spring-boot:run" >nul
if %ERRORLEVEL% NEQ 0 goto skipPortCheck

set "KS_PORT=8080"
if defined SERVER_PORT set "KS_PORT=%SERVER_PORT%"
if exist "%DIR%ensure-port.ps1" (
    powershell -NoProfile -ExecutionPolicy Bypass -File "%DIR%ensure-port.ps1" -Port %KS_PORT%
    if %ERRORLEVEL% NEQ 0 (
        echo [ERROR] Pre-flight port check failed for port %KS_PORT%.
        endlocal & exit /b 1
    )
)

:skipPortCheck
if exist "%DIR%.mvn\wrapper\maven-wrapper.jar" goto runWrapper

echo [INFO] Downloading Maven Wrapper jar...
powershell -Command "[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12; (New-Object Net.WebClient).DownloadFile('https://repo.maven.apache.org/maven2/org/apache/maven/wrapper/maven-wrapper/3.2.0/maven-wrapper-3.2.0.jar', '%DIR%.mvn\wrapper\maven-wrapper.jar')"

:runWrapper
if exist "%DIR%.mvn\wrapper\maven-wrapper.jar" goto execWrapper

echo [ERROR] Could not load Maven Wrapper. Checking for global 'mvn'...
mvn %*
set "MVN_EXIT=%ERRORLEVEL%"
endlocal & exit /b %MVN_EXIT%

:execWrapper
java -Dmaven.multiModuleProjectDirectory="%BASE_DIR%" -cp "%DIR%.mvn\wrapper\maven-wrapper.jar" org.apache.maven.wrapper.MavenWrapperMain %*
set "MVN_EXIT=%ERRORLEVEL%"
endlocal & exit /b %MVN_EXIT%
