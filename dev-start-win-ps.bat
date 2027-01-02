
@echo off

docker compose up -d
if errorlevel 1 (
    pause
    exit /b 1
)

call mvn spring-boot:run -Dspring-boot.run.profiles=dev

pause
