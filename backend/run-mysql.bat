@echo off
title KisanSetu Backend (MySQL Mode)
color 0A
cd /d "%~dp0"
echo ========================================================
echo Starting KisanSetu with MySQL Profile...
echo Make sure MySQL server is running on port 3306!
echo ========================================================
call mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=mysql"
pause

