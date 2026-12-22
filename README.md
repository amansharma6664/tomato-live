# Tomato Live
Order dispatch and live tracking backend (Java 25, Spring Boot).

## Run
    mvn spring-boot:run
API docs: http://localhost:8080/docs

## Environment
`JWT_SECRET` (32+ chars, required in deployment), `EVAL_ENABLED=true`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`,
`DB_URL`, `DB_USER`, `DB_PASSWORD` (default: local H2 file).
