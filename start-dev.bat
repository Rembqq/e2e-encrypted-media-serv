
@echo off

docker compose up -d postgres minio

call mvn spring-boot:run -Dspring-boot.run.profiles=dev

pause
