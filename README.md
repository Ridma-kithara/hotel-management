# Hotel Management Microservices (`msbooking`, `mslogin`, `mspayment`)

A Spring Boot 3 coursework project split into three small REST services for a hotel booking flow:

| Module | Port | Database (MySQL) | Responsibility |
|---|---|---|---|
| `msbooking` | 8082 | `bookings_db` | Rooms and bookings |
| `mslogin` | 8081 | `employee_db` | Employee registration, login and roles |
| `mspayment` | 8083 | `payment_db` | Payments (records only — no real gateway) |

> Coursework / demo project. The endpoints are **unauthenticated**, payments are just database records, and `mslogin` does not issue tokens. See [Security notes](#security-notes) before deploying anywhere public.

---

## Repository layout

```text
hotel-management/
├── .gitignore
├── README.md
├── msbooking/     # Spring Boot app, port 8082 — room + booking endpoints
├── mslogin/       # Spring Boot app, port 8081 — employee login/registration API
└── mspayment/     # Spring Boot app, port 8083 — payment endpoints
```

Each module is its own Maven project with its own wrapper (`mvnw` / `mvnw.cmd`) and `pom.xml`.

---

## Modules and endpoints

### `mslogin` (8081)

The most complete module. Passwords are BCrypt-hashed, requests/responses use DTOs, and the password hash is never returned. It is kept in sync with the standalone [`login`](https://github.com/Ridma-kithara/login) repository.

| Method | Path | Description |
|---|---|---|
| `POST` | `/login` | `{ "email", "password" }` → `200` with `{ id, name, email, role: { id, name } }`; `401` for bad credentials |
| `GET` | `/employees` | List employees (public view, no password) |
| `POST` | `/employees/register` | `{ "name", "email", "password", "roleId" }` (or `"roleName"`) → `201`; `409` duplicate email; `400` validation error |
| `DELETE` | `/employees/{id}` | `204` or `404` |
| `GET` | `/roles` | List `{ id, name }` roles |

Registration requires an existing role in the `role` table; roles are **not** seeded automatically. New passwords must be at least 8 characters. Legacy plaintext rows in an older `employee_db` are re-hashed with BCrypt on the next successful login.

### `msbooking` (8082)

| Method | Path | Description |
|---|---|---|
| `GET` | `/bookings` | List all bookings |
| `POST` | `/bookings/create` | Create a booking from a JSON `Booking` entity |
| `DELETE` | `/bookings/{id}` | Delete a booking |
| `GET` | `/api/rooms` | List rooms as `RoomModel` (`id`, `roomNumber`, `roomType`, `price`, `status`) |

Example create request (the `room` reference must already exist in `room`):

```json
{
  "customerName": "Jane Doe",
  "room": { "id": 1 },
  "checkInDate": "2026-12-24",
  "checkoutDate": "2026-12-27",
  "paymentStatus": "pending"
}
```

Entities: `Room` (`roomNumber`, `roomType`, `price`, `status`), `Booking` (`customerName`, `room`, `checkInDate`, `checkoutDate`, `paymentStatus`). No API exists to create rooms or validate availability/dates — rooms must be inserted into the database directly.

### `mspayment` (8083)

| Method | Path | Description |
|---|---|---|
| `GET` | `/payments` | List all payments |
| `POST` | `/payments/create` | Create a payment from a JSON `Payment` entity |
| `DELETE` | `/payments/{id}` | Delete a payment |

Example create request:

```json
{
  "customerName": "Jane Doe",
  "bookingId": 1,
  "amount": 250.0,
  "paymentDate": "2026-12-24",
  "status": "paid"
}
```

Entities: `Payment` and `Transaction` (`payment`, `transactionDate`, `amount`, `method`). `Transaction` has a repository but no controller or service, so transactions are not created through the API. No card data is handled and no payment provider is integrated.

---

## Tech stack

| Layer | Technology |
|---|---|
| Language | Java 21 (pom files originally targeted Java 22; no Java 22-only features are used) |
| Framework | Spring Boot 3.3.3, Spring Web, Spring Data JPA |
| Database | MySQL 8 (`mysql-connector-j`), H2 in-memory for tests |
| Security (mslogin) | `spring-security-crypto` (`BCryptPasswordEncoder`) |
| Build | Maven (wrapper included in each module) |

---

## Getting started

### Requirements

- JDK 21
- MySQL 8 running on `localhost:3306` (only for running the apps; tests use H2)
- No Node/npm frontend is included

### 1. Create databases and roles

```sql
CREATE DATABASE IF NOT EXISTS bookings_db;
CREATE DATABASE IF NOT EXISTS employee_db;
CREATE DATABASE IF NOT EXISTS payment_db;

USE employee_db;
CREATE TABLE IF NOT EXISTS role (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL
);
INSERT INTO role (name) VALUES ('Admin'), ('Staff');
```

Hibernate (`ddl-auto=update`) creates or updates the entity tables on startup.

### 2. Configure database credentials

Each module reads environment variables, falling back to local XAMPP defaults:

| Module | `DB_URL` default | `DB_USERNAME` | `DB_PASSWORD` |
|---|---|---|---|
| `msbooking` | `jdbc:mysql://localhost:3306/bookings_db` | `root` | *(empty)* |
| `mslogin` | `jdbc:mysql://localhost:3306/employee_db` | `root` | *(empty)* |
| `mspayment` | `jdbc:mysql://localhost:3306/payment_db` | `root` | *(empty)* |

Set the variables in your shell/IDE or deployment environment. Never commit real credentials.

### 3. Run each service

```bash
cd mslogin    && ./mvnw spring-boot:run    # http://localhost:8081
cd msbooking  && ./mvnw spring-boot:run    # http://localhost:8082
cd mspayment  && ./mvnw spring-boot:run    # http://localhost:8083
```

On Windows use `mvnw.cmd spring-boot:run`.

CORS: `msbooking` allows `http://localhost:3000` for GET/POST/PUT/DELETE via `WebConfig`. `mslogin` and `mspayment` ship without CORS configuration; add one if a browser frontend on another origin calls them.

---

## Tests

Each module has an in-memory H2 test configuration, so no MySQL server is required.

```bash
cd mslogin   && ./mvnw test
cd msbooking && ./mvnw test
cd mspayment && ./mvnw test
```

| Module | Test class | Tests | Coverage |
|---|---|---|---|
| `mslogin` | `EmployeeServiceTest` | 9 | BCrypt registration, duplicate email → 409, unknown role → 400, short password → 400, BCrypt login, wrong password/unknown email → 401, legacy plaintext upgrade on success only |
| `mslogin` | `LoginControllerTest` | 2 | Login JSON contains no `password` field; invalid credentials → 401 |
| `mslogin` | `MsloginApplicationTests` | 1 | Spring context loads with H2/JPA |
| `msbooking` | `MsbookingApplicationTests` | 1 | Spring context loads with H2/JPA |
| `mspayment` | `MspaymentApplicationTests` | 1 | Spring context loads with H2/JPA |

**Verified on 2026-12-24** with JDK 21 + Maven 3.9.9: `mslogin` 12/12, `msbooking` 1/1, `mspayment` 1/1 — all `BUILD SUCCESS`. The previously committed `target/` folders (compiled with Java 22, including stale classes with no matching source) were removed from Git; keeping them caused `UnsupportedClassVersionError` and confused the build.

---

## Security notes

- **No authentication on any endpoint.** `/login` verifies credentials but returns no token or session. Anyone who can reach the services can list/delete bookings, payments and employees, register a new employee, or create records. This is not safe for public deployment.
- **`mslogin`** stores BCrypt hashes (`$2a$...`) and returns DTOs only; plaintext passwords from older databases are upgraded on successful login. See the standalone `login` repository README for details.
- **`msbooking` and `mspayment`** accept JPA entities directly as request bodies. Clients can set any field (including IDs and status strings) and there is no server-side validation or business rule checking. This is acceptable only for a local coursework demo.
- **`mspayment` is not a payment processor:** no gateway, no card processing, no PCI scope. Do not store real card data in it.
- Database credentials default to `root` with an empty password for local XAMPP use and are overridable via environment variables.
- `spring.jpa.hibernate.ddl-auto=update` is for local development; use migrations for anything real.
- SQL logging is disabled (`show-sql=false`) by default.

## Known limitations

- No room-creation endpoint or room seeding; no availability/overlap checks or date validation for bookings.
- Services do not call each other: a booking is not linked to payment or login records beyond plain IDs. There are no distributed transactions.
- `Transaction` is mapped but unused by the API.
- No API gateway, service discovery, Docker Compose or CI.
- No pagination, validation annotations, OpenAPI docs or frontend.

## Future improvements

- Add Spring Security with JWT and restrict employee management endpoints to admins
- Use DTOs + Bean Validation for `msbooking` and `mspayment`, and add CRUD tests for those controllers/services
- Add room creation/seeding, booking date and availability validation, and a payment → booking status flow
- Add Flyway migrations and Docker Compose for MySQL + the three services
- Add CORS configuration driven by an environment variable

---

## Credits and license

Coursework project from the ICBT Campus / Cardiff Metropolitan University programme. Contributors are recorded in the Git history.

No open-source license is granted at this time; the code is shared for portfolio and educational review only. Please contact the repository owner before reusing any part of it.
