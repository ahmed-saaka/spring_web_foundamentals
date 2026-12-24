# Frontline Tickets: Events API

An extended Spring Boot API for the **Spring Web Fundamentals** applied lab.

## What this is

Frontline Tickets is an events platform with an API for managing events, ticket types and ticket claims.

The application uses a layered structure with controller, service and repository layers. It uses Spring Boot 4.1.2, JDK 21, PostgreSQL and Spring JDBC for data persistence.

The original event and ticket-type CRUD endpoints have been retained, with additional functionality for claiming tickets safely and checking ticket availability.

## Requirements

- JDK 21
- Maven
- PostgreSQL

## Database configuration

Create two PostgreSQL databases:

- `frontline_tickets` – application database
- `frontline_tickets_test` – test database

Set the `DB_PASSWORD` environment variable to the password for your PostgreSQL user before running the application. The default database URL and username are configured for local development, and can be overridden with environment variables.

For PowerShell:

```powershell
$env:DB_PASSWORD="your_postgres_password"
# Optional overrides when your local PostgreSQL settings differ
$env:DB_URL="jdbc:postgresql://localhost:5432/frontline_tickets"
$env:DB_USERNAME="postgres"
```

The test suite uses `frontline_tickets_test` by default. Set `TEST_DB_URL` if the test database is hosted at a different URL. The application and test configurations both use `DB_USERNAME` and `DB_PASSWORD`; no database password is stored in the project files.

The application fails to start if `DB_PASSWORD` is not set, because the property has no default value.

On startup the application runs `src/main/resources/schema.sql` to create its tables. The tests also load `src/test/resources/test-data.sql`. `spring.sql.init.mode=always` runs these scripts on every start. That is acceptable for this lab but is not production-safe; use a migration tool before deploying.

## Running the application

```bash
mvn spring-boot:run
```

The API starts at:

`http://localhost:8080`

The Swagger UI is available at:

`http://localhost:8080/swagger-ui.html`

The OpenAPI specification is available at:

`http://localhost:8080/v3/api-docs`

A generated OpenAPI specification is also included in `openapi.json`.

## API endpoints

### Events

| Method | Path | Description |
|---|---|---|
| GET | `/api/events` | List events |
| GET | `/api/events/{id}` | Fetch an event |
| POST | `/api/events` | Create an event |
| PUT | `/api/events/{id}` | Update an event |
| DELETE | `/api/events/{id}` | Delete an event |

### Ticket types

| Method | Path | Description |
|---|---|---|
| GET | `/api/events/{eventId}/ticket-types` | List an event's ticket types |
| GET | `/api/events/{eventId}/ticket-types/{id}` | Fetch a ticket type |
| POST | `/api/events/{eventId}/ticket-types` | Create a ticket type |
| PUT | `/api/events/{eventId}/ticket-types/{id}` | Update a ticket type |
| DELETE | `/api/events/{eventId}/ticket-types/{id}` | Delete a ticket type |
| GET | `/api/events/{eventId}/ticket-types/{ticketTypeId}/availability` | Check ticket availability |

### Ticket claims

| Method | Path | Description |
|---|---|---|
| POST | `/api/events/{eventId}/claims` | Claim tickets for an event |
| GET | `/api/events/{eventId}/claims/{claimId}` | Retrieve a claim belonging to an event |

Ticket claims require an `Idempotency-Key` request header. Repeating a request with the same key and the same request details returns the previously saved claim instead of creating another claim. Reusing the same key with different request details returns `409 Conflict`.

The claim operation checks available capacity before reserving tickets. Requests that exceed available capacity are rejected. Inventory updates and claim history are stored in the database within a transaction.

Successful claims return `201 Created` and a `Location` header pointing to the created claim.

## Testing

Run the automated tests using:

```bash
mvn test
```

The tests use the separate `frontline_tickets_test` database.

## Project documentation

- `API_DESIGN.md` – original API design note.
- `openapi.json` – generated OpenAPI specification.
- `TESTING.md` – test execution, results and limitations.
- `DESIGN_RATIONALE.md` – implementation decisions and design reasoning.
- `src/main/resources/schema.sql` – database schema applied on startup.
- `src/test/resources/test-data.sql` – sample data loaded for the tests.