# Eagle Bank API

Java 21+/Spring Boot 3.3.3 REST API for users, accounts, and transactions. JWT-authenticated, H2 for dev, Spring Data JPA, and OpenAPI/Swagger.

## Stack
- Spring Boot (Web, Security, Data JPA, Actuator)
- JWT (stateless)
- H2 (in-memory dev DB)
- springdoc-openapi (Swagger UI)
- Gradle

## Run
```bash
./gradlew :app:bootRun
# Open Swagger UI:
# http://localhost:8080/swagger-ui