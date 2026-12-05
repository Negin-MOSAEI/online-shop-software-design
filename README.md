# Online Shop — Software Design Project (Phase 2)

**Amirkabir University of Technology (Tehran Polytechnic)**  
Faculty of Mathematics and Computer Science — Software Design Principles (Fall 1405)  
Instructor: Dr. Hanieh Fallah | Head TA: Amir Mohammad Zaker

## Team Members & Responsibilities

| Member | Student ID | Role & Key Contributions |
| :--- | :--- | :--- |
| **Negin Mousaei Jou (نگین موسی‌یی‌جو)** | `40213434` | System Architecture Modeling & all 6 UML Diagrams (`Class`, `Object`, `Activity`, `Component`, `Deployment`, and Bonus `Sequence`), Final Phase 2 Design PDF Documentation, PR Code Reviews, Repository & README Integration |
| **Aida Rahimi (آیدا رحیمی)** | `40211015` | Full SOLID Refactoring (SRP, OCP, LSP, ISP, DIP), PostgreSQL/JDBC Persistence Layer & Atomic Transactions, `AppConfig` Composition Root, 16 JUnit 5 Automated Test Suites (104 Tests) |

## UML Diagrams & Design Documentation

- `diagrams/01_Class_Diagram.png` — Complete SOLID-refactored layered class diagram
- `diagrams/02_Object_Diagram.png` — Runtime object snapshot (checkout, verified payment & review)
- `diagrams/03_Activity_Diagram.png` — End-to-end atomic checkout & payment workflow
- `diagrams/04_Component_Diagram.png` — High-level component architecture with Ball-and-Socket interfaces
- `diagrams/05_Deployment_Diagram.png` — Application host (Java 17 JVM) & PostgreSQL 19 deployment
- `diagrams/06_Sequence_Diagram_Bonus.png` — Bonus sequence diagram for checkout & payment confirmation
- `docs/Phase2_Design_Document_OnlineShop.pdf` — Complete Phase 2 Architecture & SOLID Design Document

---

A Java 17 command-line online shop application built with Maven, JDBC, and PostgreSQL. The application is organized into presentation, application/service, domain, and infrastructure layers. Repository interfaces separate business logic from the persistence implementation.

## Technology Stack

- Java 17
- Maven
- PostgreSQL
- JDBC
- JUnit (automated tests)

## Architecture

The main dependency flow is:

```text
CLI
 |
 v
Services
 |
 v
Repository interfaces
 |
 v
JDBC repositories
 |
 v
PostgreSQL
```

The domain model contains entities, value objects, enums, and domain exceptions. Infrastructure contains database connectivity, JDBC repository implementations, ID generation, demo-data seeding, and the simulated payment gateway.

### Source layout

```text
src/
├── main/java/org/example/
│   ├── Main.java                 # Application entry point
│   ├── config/
│   │   └── AppConfig.java        # Runtime dependency composition
│   ├── cli/                      # CLI menus, input, and output
│   ├── model/                    # Domain entities, enums, value objects, exceptions
│   ├── repository/               # Repository contracts
│   ├── security/                 # Password-encoding abstraction and implementation
│   ├── service/                  # Application and business services
│   │   └── port/                 # Service-level dependency contracts
│   └── infrastructure/
│       ├── bootstrap/            # Demo data seeding
│       ├── id/                   # ID generator implementation
│       ├── payment/              # Simulated payment gateway
│       └── persistence/
│           ├── jdbc/             # PostgreSQL/JDBC repository implementations
│           └──                  # Connection provider and database connection
└── test/java/org/example/        # Unit and JDBC/repository tests
```

### Main components

- `Main` initializes the console input/output objects, creates the application menu through `AppConfig`, runs the CLI, and closes the input resource.
- `AppConfig` is the composition root. It creates the runtime infrastructure, JDBC repositories, services, and CLI components.
- `cli` handles user interaction and delegates business operations to services.
- `service` contains use-case logic and business rules. Responsibilities are separated across account, catalog, inventory, review, cart, checkout, payment, and order services.
- `repository` defines persistence contracts. Services depend on these interfaces rather than concrete JDBC classes.
- `infrastructure.persistence.jdbc` contains the PostgreSQL implementations of repository contracts.
- `model` contains domain entities, value objects, enums, and typed exceptions.

### PostgreSQL and in-memory repositories

The normal application runtime is configured to use PostgreSQL through JDBC repositories. `ConnectionProvider` abstracts connection creation, and `EnvConnectionProvider` obtains connection settings through environment variables.

In-memory repository implementations are retained for isolated unit tests. Tests inject these implementations directly; they are not an automatic fallback for a failed PostgreSQL connection.

## Prerequisites

- JDK 17
- Maven
- A running PostgreSQL instance
- A database schema compatible with the current application version

Check the installed Java and Maven versions:

```powershell
java -version
mvn -version
```

## Database setup

The development database used by the project is named `online_shop`. The reported schema contains these tables:

- `users`
- `user_addresses`
- `categories`
- `products`
- `carts`
- `cart_items`
- `orders`
- `order_items`
- `payments`
- `payment_transactions`
- `reviews`
- `stock_changes`

Create a database and application user (run as a PostgreSQL administrator, and replace the example password):

```sql
CREATE USER online_shop_app WITH PASSWORD 'REPLACE_WITH_STRONG_PASSWORD';
CREATE DATABASE online_shop OWNER online_shop_app;
```

Apply the project's schema/DDL scripts to the database before running the application or JDBC tests. The exact schema-script path and migration order must be confirmed from the repository; creating an empty database is not sufficient. Ensure that the application user has the required table and sequence permissions.

## Configuration

`DatabaseConnection` reads these environment variables:

| Variable | Description | Example |
|---|---|---|
| `DB_URL` | PostgreSQL JDBC URL | `jdbc:postgresql://localhost:5432/online_shop` |
| `DB_USER` | Database username | `online_shop_app` |
| `DB_PASSWORD` | Database password | Set to a secret value |

Example for the current PowerShell session:

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/online_shop"
$env:DB_USER = "online_shop_app"
$env:DB_PASSWORD = "REPLACE_WITH_STRONG_PASSWORD"
```

Do not commit real credentials to Git or store them in source files. Configure production secrets through the host's secure environment or a secrets manager.

### Optional demo data

Demo data is disabled unless explicitly enabled. To request demo seeding:

```powershell
$env:SEED_DEMO_DATA = "true"
$env:DEMO_ADMIN_PASSWORD = "REPLACE_WITH_ADMIN_PASSWORD"
$env:DEMO_CUSTOMER_PASSWORD = "REPLACE_WITH_CUSTOMER_PASSWORD"
```

Use strong, non-default passwords. Keep demo seeding disabled in production unless there is a specific operational requirement. `DEMO_MODE` is a separate setting that affects demo-related CLI behavior, including password-reset-token display; it is not the same as `SEED_DEMO_DATA` and should not be enabled in production.

Password-reset tokens currently have a 15-minute lifetime and are single-use.

## Build and test

Run commands from the repository root.

Run the full test suite:

```powershell
mvn clean test
```

JDBC tests require a test database initialized with a schema compatible with the current code. Configure `DB_URL`, `DB_USER`, and `DB_PASSWORD` to point to a dedicated test database before running tests that access PostgreSQL. Never point automated tests at the production database.

Build the Maven package:

```powershell
mvn clean package
```

## Run the application

The application entry point is `org.example.Main`. To run it with the compiled classes and Maven runtime dependencies on Windows, first copy runtime dependencies and then launch the main class:

```powershell
mvn dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/dependency
java -cp "target/classes;target/dependency/*" org.example.Main
```

Set the database environment variables in the same terminal before launching the application. This command runs the CLI application; it does not deploy a web server or create a standalone executable JAR.

## Deployment checklist

1. Install JDK 17 and a compatible Maven version on the target build environment.
2. Provision PostgreSQL and create the application database and least-privilege application user.
3. Apply the schema scripts that match the application revision.
4. Configure `DB_URL`, `DB_USER`, and `DB_PASSWORD` securely on the target host.
5. Keep `SEED_DEMO_DATA` disabled and do not enable `DEMO_MODE` in production by default.
6. Run `mvn clean test` against a dedicated test database, not the production database.
7. Run `mvn clean package` and stage the compiled application and runtime dependencies.
8. Start `org.example.Main` with the required environment variables.
9. Verify database connectivity and the expected CLI functionality using a controlled deployment check.

Before a release, verify whether the project configures an executable JAR/manifest or a service wrapper in `pom.xml`. The current run instructions use the main class and a runtime classpath because a standalone executable-JAR configuration has not been confirmed.

## Recent architectural and refactoring work

The project has undergone several refactoring and hardening changes, including:

- Moved runtime dependency construction from `Main` into `AppConfig`.
- Added dependency abstractions for password encoding, ID generation, and JDBC connection creation.
- Split user, product, order, checkout, payment, inventory, and review responsibilities into more focused services.
- Centralized authorization checks in `AuthorizationPolicy`.
- Added explicit order-state transition rules and cancellation handling that restores stock transactionally and supports refund flow through the configured payment gateway.
- Improved in-memory repository copy behavior and added repository contract tests.
- Replaced sorting-selection branching with comparator-based strategies and introduced a `MenuItem` abstraction for extensible menu options.
- Optimized purchase verification with SQL `EXISTS` and reduced N+1 queries by batch-fetching order items and review authors.
- Added typed domain and persistence exceptions.
- Moved optional demo-data creation into `DemoDataSeeder` and removed hard-coded demo passwords.
- Added service and repository tests for cart, catalog, category, user, order, and persistence behavior.

The payment integration currently uses `SimulatedPaymentGateway`; it should not be represented as a live payment-provider integration.

## Current limitations and release verification

Before treating this project as a production release, verify the following directly in the repository and deployment environment:

- The exact location, contents, and application order of schema/DDL or migration scripts.
- The PostgreSQL JDBC driver version and dependency configuration in `pom.xml`.
- Whether an executable JAR, distribution archive, or service wrapper is configured.
- The final Git status and that all intended changes, including `AppConfig`, are committed.
- That JDBC tests pass against a clean test database initialized from the delivered schema.
- That production configuration uses strong secrets, least-privilege database access, and demo features disabled.

## Useful commands

```powershell
# Check working tree
 git status --short

# Run tests
mvn clean test

# Build package
mvn clean package

# Inspect build output
Get-ChildItem .\target

# Show latest commit
 git log -1 --oneline
```
