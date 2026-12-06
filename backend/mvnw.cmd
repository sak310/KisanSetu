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

if exist "%DIR%.mvn\wrapper\maven-wrapper.jar" (
    goto runWrapper
)

echo [INFO] Downloading Maven Wrapper jar...
powershell -Command "[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12; (New-Object Net.WebClient).DownloadFile('https://repo.maven.apache.org/maven2/org/apache/maven/wrapper/maven-wrapper/3.2.0/maven-wrapper-3.2.0.jar', '%DIR%.mvn\wrapper\maven-wrapper.jar')"

:runWrapper
if exist "%DIR%.mvn\wrapper\maven-wrapper.jar" (
    java -Dmaven.multiModuleProjectDirectory="%BASE_DIR%" -cp "%DIR%.mvn\wrapper\maven-wrapper.jar" org.apache.maven.wrapper.MavenWrapperMain %*
) else (
    echo [ERROR] Could not load Maven Wrapper. Checking for global 'mvn'...
    mvn %*
)

endlocal
