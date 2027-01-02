
#!/bin/bash

docker compose up -d || exit 1

./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
