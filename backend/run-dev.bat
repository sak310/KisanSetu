@echo off
title KisanSetu Backend (Dev Mode)
color 0A
cd /d "%~dp0"
echo Starting KisanSetu with Dev Profile...
call mvnw.cmd spring-boot:run
pause

