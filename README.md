# POSSystem

POSSystem is a backend REST API for a point-of-sale system. The application supports multiple stores and branches, with authentication and access control.

## Features

- User and store registration, sign-in, sign-out, and token refresh
- Email confirmation and password reset requests
- Store, branch, employee, and user management
- Product, category, inventory, and customer management
- Order and refund processing, and shift reporting
- Administration, support reports, system settings, and activity logging
- JWT authentication and store-level data access restrictions

## Technology Stack

- Java 25
- Spring Boot 4.1.1, Spring Web MVC, Spring Security, and Spring Data JPA
- PostgreSQL
- Maven
- JWT and BCrypt for authentication and password protection

## Prerequisites

- JDK 25
- A PostgreSQL instance and database
- An SMTP server for email features (the default local SMTP server is `localhost:1025`)

## Configuration

Configuration is read from environment variables. You can create a local `.env` file in the project root; it is excluded from Git. Example:

```dotenv
DB_URL=jdbc:postgresql://localhost:5432/possystem
DB_USERNAME=postgres
DB_PASSWORD=change_me

# Set a random, secret value of sufficient length for signing JWT tokens.
JWT_SECRET=set_your_own_secret_value

# Optional JWT token settings
JWT_ACCESS_TOKEN_VALIDITY_MS=900000
JWT_REFRESH_TOKEN_VALIDITY_DAYS=14

# SMTP settings (defaults are suitable for a local SMTP server)
MAIL_HOST=localhost
MAIL_PORT=1025
MAIL_USERNAME=
MAIL_PASSWORD=
MAIL_SMTP_AUTH=false
MAIL_SMTP_STARTTLS=false
MAIL_FROM=no-reply@possystem.local

FRONTEND_URL=http://localhost:4200
CORS_ALLOWED_ORIGINS=http://localhost:3000,http://localhost:8080
```

Replace the example database values and `JWT_SECRET` with your own settings. Do not share your `.env` file or secret values. `FRONTEND_URL` is used in links sent by email, and `CORS_ALLOWED_ORIGINS` accepts a comma-separated list of allowed origins.

The database schema must exist before starting the application: Hibernate is configured with `ddl-auto=validate` and will not create tables automatically. Existing SQL migrations are located in `src/main/resources/db/`; apply the appropriate migrations to your database before starting the application.

## Running the Application

From the project root, start the application with the Maven Wrapper:

```bash
./mvnw spring-boot:run
```

On Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

By default, the application starts at `http://localhost:8080`.

## Tests and Build

Run the tests:

```bash
./mvnw test
```

Build the executable JAR:

```bash
./mvnw clean package
```

On Windows, use `.\mvnw.cmd` instead of `./mvnw`. Tests use an H2 database and do not require PostgreSQL configuration.

## API

Authentication endpoints are under `/auth` (registration, sign-in, sign-out, token refresh, email confirmation, and password reset). Other endpoints are grouped by resource:

| Path | Description |
|---|---|
| `/api/store` | Stores |
| `/api/branches` | Branches |
| `/api/employees` | Employees |
| `/api/products`, `/api/categories` | Products and categories |
| `/api/inventory` | Inventory |
| `/api/customers` | Customers |
| `/api/orders` | Orders |
| `/api/refunds` | Refunds |
| `/api/shift-reports` | Shift reports |
| `/api/user` | User profile |
| `/api/support/reports` | Support reports |
| `/api/admin` | Administration |

Routes under `/api/**` require authentication. Administrative routes under `/api/admin/**` require the administrator role. Access protected routes by sending a JWT in the `Authorization: Bearer <token>` header.
