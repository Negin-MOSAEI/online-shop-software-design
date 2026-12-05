# Online Shop — Project Architecture, Components, and Deployment Guide

**Document status:** December 4, 2026  
**Primary technology stack:** Java 17, Maven, PostgreSQL, and JDBC  
**Application entry point:** `org.example.Main`

> This document reflects the project structure and changes reviewed during the development conversation up to this date. Where the exact Maven packaging configuration or database schema/migration script location has not been verified, that limitation is explicitly identified rather than guessed.

---

## 1. Overview and High-Level Architecture

This project is a Java-based online shop. Its current user interface is a command-line interface (CLI). Application and business logic live in service classes. Data access is defined through repository interfaces, with JDBC/PostgreSQL implementations used by the running application.

The main dependency flow is:

```text
CLI (Presentation)
        |
        v
Services (Application / Business Logic)
        |
        v
Repository Interfaces
        |
        v
JDBC Repository Implementations
        |
        v
PostgreSQL
```

The domain model contains entities, enums, and value objects. Infrastructure classes implement technical concerns such as database connections, ID generation, and payment gateway integration.

### Important: database selection

- **Normal application runtime:** uses `Jdbc...Repository` implementations and connects to PostgreSQL.
- **Unit tests:** can inject `InMemory...Repository` implementations directly into services.
- **Services:** should depend on repository interfaces, not on JDBC or in-memory implementation classes.

In-memory repositories are therefore not a fallback database for normal application execution. They are retained for fast, isolated, and controlled tests.

---

## 2. Source Layout and Package Responsibilities

The main known structure under `src/main/java/org/example` is:

```text
src/
├── main/
│   └── java/org/example/
│       ├── Main.java
│       ├── config/
│       │   └── AppConfig.java
│       ├── cli/
│       │   ├── MainMenuCli.java
│       │   ├── UserCli.java
│       │   ├── ProductCli.java
│       │   ├── CategoryCli.java
│       │   ├── CartCli.java
│       │   ├── OrderCli.java
│       │   ├── InputReader.java
│       │   └── ConsolePrinter.java
│       ├── infrastructure/
│       │   ├── bootstrap/
│       │   │   └── DemoDataSeeder.java
│       │   ├── id/
│       │   │   └── UuidGenerator.java
│       │   ├── payment/
│       │   │   └── SimulatedPaymentGateway.java
│       │   └── persistence/
│       │       ├── DatabaseConnection.java
│       │       ├── ConnectionProvider.java
│       │       ├── EnvConnectionProvider.java
│       │       └── jdbc/
│       │           ├── JdbcUserRepository.java
│       │           ├── JdbcAddressRepository.java
│       │           ├── JdbcCategoryRepository.java
│       │           ├── JdbcProductRepository.java
│       │           ├── JdbcCartRepository.java
│       │           ├── JdbcOrderRepository.java
│       │           ├── JdbcPaymentRepository.java
│       │           └── other JDBC implementations
│       ├── model/
│       │   ├── entity/
│       │   ├── enums/
│       │   ├── exception/
│       │   └── vo/
│       ├── repository/
│       ├── security/
│       └── service/
│           └── port/
└── test/
    └── java/org/example/
        ├── infrastructure/
        ├── model/
        └── service/
```

This is an architectural overview and lists representative files; it is not intended to be a complete inventory of every class.

### `Main` and `AppConfig`

- `Main` is the application entry point. It initializes the `Scanner`, `InputReader`, and `ConsolePrinter`, obtains the main menu from `AppConfig`, and starts the CLI.
- `AppConfig.createMainMenu(...)` acts as the **Composition Root**. It creates the runtime repository implementations, infrastructure dependencies, services, and CLI objects, then wires them together.
- In the current runtime configuration, JDBC repositories are selected. Unit tests select in-memory implementations within the tests themselves.

### CLI layer

CLI classes handle input, output, menu navigation, and interaction with the user. They should delegate business rules and application operations to services rather than implementing those rules themselves.

### Service layer

Services implement use cases and business rules. Important service classes include:

- **Users and accounts:** `UserService`, `AuthService`, `ProfileService`, `AddressService`, `PasswordResetService`, and `SessionContext`
- **Products and catalog:** `CatalogService`, `InventoryService`, `ReviewService`, `ProductAdminService`, and `CategoryService`
- **Cart and orders:** `CartService`, `OrderService`, `CheckoutService`, `PaymentService`, `OrderAdminService`, and `OrderCancellationService`
- **Authorization and purchase verification:** `AuthorizationPolicy` and `ProductPurchaseVerifier`

Some higher-level services retain coordinator or facade responsibilities so that the CLI can invoke related operations through a simpler interface.

### Repository layer

Repository interfaces define the contracts for data access. Examples include `UserRepository`, `ProductRepository`, `CategoryRepository`, `CartRepository`, `OrderRepository`, and `PaymentRepository`.

JDBC implementations live under `infrastructure.persistence.jdbc`. In-memory implementations are used by tests to provide fast, isolated, and controllable data access.

### Domain model and security

- `model.entity`: domain entities such as User, Product, Category, Cart, and Order.
- `model.vo`: value objects such as Address, ContactInfo, and Money.
- `model.enums`: domain roles, statuses, and other enumerated values.
- `model.exception`: domain and validation exceptions, including typed exceptions.
- `security`: password hashing abstractions and implementations, including `PasswordEncoder` and `PasswordHasher`.
- `service.port`: dependency contracts such as `IdGenerator`.

### PostgreSQL connection infrastructure

`ConnectionProvider` defines how a JDBC connection is obtained. `EnvConnectionProvider` delegates to `DatabaseConnection`, which reads connection settings from environment variables. JDBC repositories use this provider, avoiding repeated connection-creation logic inside each repository.

---

## 3. Database

The reported development and test database is PostgreSQL, named `online_shop`. The currently reported schema contains these 12 tables:

1. `users`
2. `user_addresses`
3. `categories`
4. `products`
5. `carts`
6. `cart_items`
7. `orders`
8. `order_items`
9. `payments`
10. `payment_transactions`
11. `reviews`
12. `stock_changes`

**Important:** The exact names and locations of the DDL or migration files were not established in the information reviewed for this document. When deploying to a fresh database, locate and apply the schema-creation scripts that are actually present in the repository. Creating an empty database alone is not sufficient. If the repository does not contain a deployable schema script, DDL matching the current application version must be prepared before deployment.

### Example database and application-user creation

Run the following as a PostgreSQL administrator. Replace the example password with a strong secret:

```sql
CREATE USER online_shop_app WITH PASSWORD 'REPLACE_WITH_STRONG_PASSWORD';
CREATE DATABASE online_shop OWNER online_shop_app;
```

After applying the schema, make sure the application user has the permissions required to read and write the tables and use any sequences. The exact grants depend on the schema ownership and how the DDL is applied.

---

## 4. Runtime and Deployment Prerequisites

- JDK 17
- A Maven version compatible with the project
- PostgreSQL (version 19 was reported in the development environment)
- Network access from the application host to PostgreSQL
- The project database schema, matching the version of the application being deployed

Check the installed tool versions in the target environment:

```powershell
java -version
mvn -version
```

---

## 5. Environment Configuration

`DatabaseConnection` reads the following environment variables:

| Variable | Purpose | Example |
|---|---|---|
| `DB_URL` | JDBC database URL | `jdbc:postgresql://localhost:5432/online_shop` |
| `DB_USER` | Database username | `online_shop_app` |
| `DB_PASSWORD` | Database user's password | Secret value |

Example PowerShell configuration (valid only for the current terminal session):

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/online_shop"
$env:DB_USER = "online_shop_app"
$env:DB_PASSWORD = "REPLACE_WITH_STRONG_PASSWORD"
```

Do not put real credentials in Git, source code, public sample files, or project reports. On a server, provide these values through secure operating-system or service configuration, or a secrets-management system.

### Demo data

The seeder is invoked through `DemoDataSeeder.seedIfEnabled(...)` and runs only when explicitly enabled:

```powershell
$env:SEED_DEMO_DATA = "true"
$env:DEMO_ADMIN_PASSWORD = "REPLACE_WITH_ADMIN_PASSWORD"
$env:DEMO_CUSTOMER_PASSWORD = "REPLACE_WITH_CUSTOMER_PASSWORD"
```

- `SEED_DEMO_DATA=true` requests that demo data be seeded.
- Demo administrator and customer passwords must be supplied through the environment; do not hard-code them.
- Demo seeding should normally remain disabled in Production.
- `DEMO_MODE` is a separate CLI setting used for demo-related behavior, including the display of password-reset tokens. Do not confuse it with `SEED_DEMO_DATA`. Do not enable Demo Mode in a real production environment.

In the current implementation, password-reset tokens have a limited lifetime of 15 minutes and are single-use.

---

## 6. Build and Run on Windows PowerShell

Run commands from the repository root.

Run the test suite:

```powershell
mvn clean test
```

The project contains both in-memory unit tests and JDBC/repository tests. For the complete test suite, the database environment variables must point to a **test database** with a schema compatible with the code. Never run tests against the Production database.

Build the Maven package:

```powershell
mvn clean package
```

To copy runtime dependencies alongside the compiled classes:

```powershell
mvn dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/dependency
```

After building, run the application from the project root using this classpath:

```powershell
java -cp "target/classes;target/dependency/*" org.example.Main
```

This command puts the compiled classes and runtime libraries on the classpath. PostgreSQL environment variables must be configured before running it.

To run the application from an IDE, select `org.example.Main` as the Main Class and configure the environment variables in the Run Configuration.

### Inspect build output

```powershell
Get-ChildItem .\target
Get-ChildItem .\target\dependency
```

If the desired deliverable is a single executable JAR that can be launched with `java -jar`, the Maven packaging and executable Manifest configuration in `pom.xml` must be inspected and, if necessary, added. The classpath-based command above does not depend on such a configuration.

---

## 7. Server Deployment Notes

Suggested deployment sequence:

1. Install JDK 17 and prepare the Java runtime environment.
2. Create a dedicated PostgreSQL database and application user.
3. Apply the schema compatible with the same application version.
4. Configure `DB_URL`, `DB_USER`, and `DB_PASSWORD` in the service environment.
5. Run the build and tests in CI or a pre-release environment.
6. Transfer the build output and runtime dependencies to the server.
7. Launch `org.example.Main` with the appropriate classpath.
8. Verify the database connection and execute the main CLI scenarios.
9. Keep demo seeding and Demo Mode disabled in the Production environment.

The current application is an interactive CLI. For a stable background-service deployment, decide how console input and output will be handled in the target environment. Running the application in an environment without an interactive terminal may not provide a usable experience.

### Pre-deployment checklist

- [ ] The target machine has JDK 17.
- [ ] PostgreSQL is reachable.
- [ ] The database schema matches the application version.
- [ ] The database user has only the required permissions.
- [ ] No secrets are committed to Git.
- [ ] The full test suite passes against a test database.
- [ ] `SEED_DEMO_DATA` is not enabled in Production.
- [ ] `DEMO_MODE` is not enabled in Production.
- [ ] Runtime output and logs have been checked.

---

## 8. Completed Refactoring and Improvements

The following are the main changes confirmed during the development process.

### Dependency management and architecture

- Removed service default constructors that created in-memory repositories internally; dependencies are injected from outside.
- Injected `PasswordEncoder`, `IdGenerator`, and `ConnectionProvider` instead of directly constructing infrastructure dependencies inside services and repositories.
- Split user and product responsibilities into more focused services.
- Introduced `AuthorizationPolicy` to centralize authorization checks.
- Moved runtime dependency-graph creation into `AppConfig` and simplified `Main`.

### Orders, payments, and inventory

- Separated checkout, payment, and order-administration responsibilities.
- Defined order state-transition rules.
- Restores stock when an order is cancelled, with transaction handling and protection against repeated execution.
- Performs a refund in the applicable cancellation flow for an already-paid order, using the current payment gateway implementation.
- Avoids unintentionally overwriting counters and concurrently maintained product values during product updates.

### Extensibility and contracts

- Replaced sorting-selection branching with a strategy/comparator-based design.
- Introduced `MenuItem` to make the main menu easier to extend.
- Improved copying and data isolation in in-memory repositories.
- Added contract tests for selected in-memory repository behaviors.

### Performance

- Uses an SQL `EXISTS` query to verify whether a user has purchased a product.
- Batch-fetches order items when listing multiple orders, instead of issuing a separate query for every order.
- Batch-fetches review authors to reduce N+1 queries when displaying product reviews.

### Error handling and security

- Introduced typed exceptions such as NotFound, Conflict, and Unauthorized.
- Introduced `PersistenceException` for JDBC-layer failures.
- Moved demo data creation into `DemoDataSeeder` and removed reliance on hard-coded demo passwords.
- Limited password-reset token lifetime and made tokens single-use.
- Separated demo-token display behavior through `DEMO_MODE`.

### Tests

Tests have been added for multiple services and repositories, including Cart, Catalog, Category, domain models, orders, users, and JDBC/in-memory repositories. The latest full `mvn clean test` run after adding `AppConfig` was reported as successful by the user.

---

## 9. Current Status and Items Requiring Final Verification

Based on the latest command outputs reported in the conversation:

- The last explicitly confirmed commit before the `AppConfig` change was `efbd14f`, with message `test: cover cart catalog and category services`.
- `AppConfig.java` was then created and `Main.java` was simplified.
- The initial missing import for `IdGenerator` was fixed.
- The full test suite after that correction was reported as successful.
- The commit containing the `AppConfig` changes has not yet been confirmed in the conversation. Before release, inspect `git status` and the Git history.
- `.vscode/` had previously appeared as an untracked directory. Do not add it to the repository unless there is an explicit reason to do so.

The following should be verified directly in the repository before final release:

1. The exact location and names of SQL or migration files, and the order in which they must be applied.
2. The PostgreSQL JDBC dependency version and final dependency configuration in `pom.xml`.
3. Whether `pom.xml` already configures an executable JAR and Manifest.
4. The Git status after the `AppConfig` change and whether the corresponding commit has been created.
5. Whether JDBC tests pass against a clean test database initialized with the delivered schema.

---

## 10. Useful Maintenance Commands

```powershell
# Check Git status
git status --short

# Run all tests
mvn clean test

# Build the Maven package
mvn clean package

# Inspect build output
Get-ChildItem .\target

# Show the latest commit
git log -1 --oneline
```

**End of document**
