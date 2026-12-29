@echo off
::docker compose down
docker compose up -d
call mvn spring-boot:run
pause
