# Architectural Evolution and SOLID Refactoring

## 1. Architectural Overview

The application follows a layered structure that separates user interaction, application logic, domain concepts, persistence contracts, and infrastructure implementations.

| Component | Responsibility |
|---|---|
| CLI | Handles user interaction and delegates operations to application services |
| Service | Coordinates use cases, business rules, and authorization |
| Model | Represents domain entities, value objects, enums, and domain exceptions |
| Repository | Defines persistence contracts required by application services |
| Infrastructure | Provides concrete technical implementations |
| Config | Constructs and connects application dependencies |

### 1.1 High-Level Architecture

```mermaid
flowchart TB
    CLI["CLI Layer"]
    Services["Application Services"]
    Domain["Domain Model"]
    Contracts["Repository Interfaces"]
    Ports["Service Ports"]
    Infrastructure["Infrastructure Implementations"]
    JDBC["JDBC Repositories"]
    Memory["In-Memory Repositories"]
    Database[("PostgreSQL")]
    Config["AppConfig<br/>Composition Root"]

    CLI --> Services
    Services --> Domain
    Services --> Contracts
    Services --> Ports
    Contracts -. implemented by .-> JDBC
    Contracts -. implemented by .-> Memory
    JDBC --> Database
    Config -. wires dependencies .-> CLI
    Config -. wires dependencies .-> Services
    Config -. selects implementations .-> JDBC
```

The diagram illustrates the main architectural boundaries. It does not imply that every service depends on every repository or that all repository implementations are used simultaneously.

### 1.2 Dependency Direction

Application services depend on repository interfaces rather than directly constructing or using JDBC repository implementations.

Infrastructure provides concrete implementations of those contracts. The composition root selects and supplies the implementations.

This reduces coupling between application logic and persistence technology and makes it possible to test services with alternative repository implementations.

## 2. Package Responsibilities

The following structure reflects the current source code.

```text
org.example
├── Main.java
├── cli/
├── config/
├── infrastructure/
│   ├── bootstrap/
│   ├── id/
│   ├── payment/
│   └── persistence/
│       ├── jdbc/
│       └── memory/
├── model/
│   ├── entity/
│   ├── enums/
│   ├── exception/
│   └── vo/
├── repository/
├── security/
└── service/
    └── port/
```

### 2.1 CLI

The `cli` package contains the presentation and interaction components:

- `MainMenuCli`
- `UserCli`
- `ProductCli`
- `CategoryCli`
- `CartCli`
- `OrderCli`
- `InputReader`
- `ConsolePrinter`
- `MenuItem`

These components handle input and output and delegate application operations to services. Business rules are kept outside the CLI classes.

`MenuItem` represents menu actions and supports a more extensible menu structure.

### 2.2 Configuration

The `config` package contains `AppConfig`, which acts as the composition root.

Its `createMainMenu(...)` method constructs infrastructure dependencies, repository implementations, services, and CLI components, then connects them into the application object graph.

### 2.3 Service Layer

The `service` package contains application-level operations and coordination.

| Area | Components |
|---|---|
| Accounts | `UserService`, `AuthService`, `ProfileService`, `AddressService`, `PasswordResetService`, `SessionContext` |
| Catalog | `CatalogService`, `CategoryService`, `ProductAdminService` |
| Inventory | `InventoryService`, `ProductPurchaseVerifier` |
| Cart | `CartService` |
| Orders | `OrderService`, `CheckoutService`, `OrderAdminService`, `OrderCancellationService` |
| Payments | `PaymentService` |
| Reviews | `ReviewService` |
| Authorization | `AuthorizationPolicy` |

The decomposition reduces the concentration of unrelated operations in large service classes.

Some services coordinate other services. In particular, `OrderService` acts as a facade/coordinator for checkout, payment, and order administration operations.

### 2.4 Domain Model

The `model` package contains the application's domain concepts.

**Entities — `model.entity`**

- `User`
- `Product`
- `Category`
- `Cart`
- `Order`
- `Payment`
- `Review`

**Value Objects — `model.vo`**

- `Address`
- `CartItem`
- `ContactInfo`
- `Money`
- `OrderItem`
- `PaymentTransaction`
- `ProductFilter`
- `ReviewContent`
- `ShippingAddress`
- `StockChange`

**Enums — `model.enums`**

- `OrderStatus`
- `PaymentStatus`
- `ProductSortOption`
- `UserRole`

**Domain Exceptions — `model.exception`**

- `DomainException`
- `ConflictException`
- `NotFoundException`
- `UnauthorizedException`
- `ValidationException`

Keeping these concepts in the domain model makes business state and domain-level rules more explicit.

### 2.5 Repository Contracts

The `repository` package defines the interfaces used by application services to access persisted data.

The current contracts include:

- `AddressRepository`
- `CancellationRepository`
- `CartRepository`
- `CategoryRepository`
- `CheckoutRepository`
- `OrderRepository`
- `PaymentConfirmationRepository`
- `PaymentRepository`
- `ProductInventoryRepository`
- `ProductRepository`
- `ReviewRepository`
- `ReviewSubmissionRepository`
- `StockChangeRepository`
- `UserRepository`

These interfaces describe the operations required by the application without exposing JDBC implementation details.

### 2.6 Infrastructure

The `infrastructure` package contains technical implementations.

| Package | Responsibility |
|---|---|
| `bootstrap` | Demo-data initialization |
| `id` | Identifier generation |
| `payment` | Simulated payment gateway |
| `persistence` | Connection abstractions and database configuration |
| `persistence.jdbc` | JDBC repository implementations |
| `persistence.memory` | In-memory repository implementations |

The JDBC and in-memory repositories provide alternative implementations of repository contracts.

The current application configuration explicitly selects JDBC implementations. In-memory implementations are available for tests and other scenarios where an in-memory repository is appropriate; they are not an automatic fallback when the database is unavailable.

### 2.7 Security and Ports

The `security` package contains:

- `PasswordEncoder`
- `PasswordHasher`

The `service.port` package contains abstractions for selected infrastructure capabilities:

- `IdGenerator`
- `PaymentGateway`

These abstractions allow application components to depend on contracts rather than specific technical implementations.

## 3. Architectural Evolution: Before vs. After

The refactoring work progressively reorganized the existing codebase. The objective was to reduce coupling, improve responsibility boundaries, and make dependencies more explicit without replacing the application's entire structure.

### 3.1 Before and After Comparison

| Concern | Before | After |
|---|---|---|
| Application configuration | Dependency construction was more distributed | Dependency construction is centralized in `AppConfig` |
| User responsibilities | Many account-related operations were concentrated in a large `UserService` | Responsibilities are separated into authentication, profile, address, password-reset, and session components |
| Product responsibilities | A large `ProductService` handled several different concerns | Catalog, inventory, product administration, and reviews have separate services |
| Order responsibilities | Several order-related concerns were concentrated in order handling | Checkout, payment, administration, and cancellation have dedicated components |
| Persistence dependencies | Some services relied on in-memory defaults | Infrastructure implementations are explicitly supplied |
| Authorization | Authorization checks were distributed across operations | Shared authorization decisions are handled through `AuthorizationPolicy` |
| Error handling | More generic exception handling | More specific domain and persistence exception types |
| Repository testing | Less explicit verification of in-memory repository contracts | Additional contract and defensive-copying tests |
| Database access | Application logic had less explicit infrastructure boundaries | Repository interfaces separate application logic from JDBC implementations |

### 3.2 Service Decomposition

One of the main changes was splitting large services into smaller components.

The product-related responsibilities were separated into:

- `CatalogService`
- `InventoryService`
- `ProductAdminService`
- `ReviewService`

The user-related responsibilities were separated into:

- `AuthService`
- `ProfileService`
- `AddressService`
- `PasswordResetService`
- `SessionContext`

Order-related responsibilities were separated into:

- `CheckoutService`
- `PaymentService`
- `OrderAdminService`
- `OrderCancellationService`

`OrderService` remains as a facade/coordinator for the related order operations.

This decomposition improves cohesion: each service has a more focused purpose and a smaller set of reasons to change.

### 3.3 Centralized Dependency Construction

The creation of repositories, services, and CLI components was centralized in `AppConfig`.

This separates object construction from application entry-point logic and makes the selected implementations visible in one place.

### 3.4 Explicit Infrastructure Dependencies

Dependencies such as connection providers, ID generators, password encoders, and payment gateways are supplied through constructors or application configuration.

This reduces hidden dependencies and makes components easier to instantiate with alternative implementations during testing.

## 4. SOLID Principles in Practice

The refactoring applies SOLID principles as practical design guidelines. The examples below describe implemented design decisions; they do not imply that every class is perfectly compliant with every principle.

### 4.1 Single Responsibility Principle (SRP)

The Single Responsibility Principle encourages a class to have one primary responsibility and one main reason to change.

The service decomposition provides concrete examples:

- Catalog operations are separated from inventory management.
- Product administration is separated from catalog queries.
- Authentication is separated from profile and address management.
- Password reset is separated from general account operations.
- Checkout, payment, order administration, and cancellation are represented by distinct components.

For example, changes to inventory operations can primarily be handled in `InventoryService` rather than modifying a large service that also handles catalog queries and product administration.

This improves cohesion and reduces the impact of unrelated changes.

### 4.2 Open/Closed Principle (OCP)

The Open/Closed Principle encourages designs that allow selected behaviors to be extended without repeatedly modifying central control structures.

Examples in the current implementation include:

**Product sorting**

`ProductSortOption` provides comparator-based sorting behavior. Adding or adjusting sorting options can be organized around the sorting abstraction instead of scattering sorting logic across catalog operations.

**Menu composition**

`MenuItem` represents menu actions and supports composing menu entries without concentrating all menu behavior in a large conditional structure.

**Repository implementations**

Repository interfaces allow alternative persistence implementations to be introduced without requiring application services to depend on concrete repository classes.

These mechanisms improve extensibility in the areas where they are applied.

### 4.3 Liskov Substitution Principle (LSP)

The Liskov Substitution Principle requires implementations of an abstraction to preserve the behavioral expectations of that abstraction.

JDBC and in-memory repositories are designed to implement the same repository contracts. This allows application components to work with an implementation through its interface rather than depending on a specific storage mechanism.

Repository contract tests and defensive-copying tests help verify consistent behavior. They provide evidence for substitutability, although they do not constitute a formal proof of LSP compliance for every implementation.

### 4.4 Interface Segregation Principle (ISP)

The Interface Segregation Principle encourages focused interfaces rather than large interfaces that force clients to depend on unrelated operations.

The repository contracts and service ports are separated by responsibility.

Examples include:

- `CancellationRepository`
- `CheckoutRepository`
- `PaymentConfirmationRepository`
- `ProductInventoryRepository`
- `PaymentGateway`
- `IdGenerator`

For example, `PaymentGateway` exposes payment initiation as a focused contract, while cancellation persistence is represented by a separate `CancellationRepository`.

This allows components to depend on the specific operations they require.

### 4.5 Dependency Inversion Principle (DIP)

The Dependency Inversion Principle encourages high-level application logic to depend on abstractions rather than concrete infrastructure implementations.

Examples in the current design include:

- Repository interfaces separate services from JDBC repository classes.
- `ConnectionProvider` abstracts database connection acquisition.
- `PasswordEncoder` abstracts password hashing.
- `IdGenerator` abstracts identifier generation.
- `PaymentGateway` abstracts payment initiation.

`AppConfig` connects these abstractions to concrete implementations during application construction.

This keeps infrastructure choices outside the core application service logic.

## 5. Dependency Injection and Composition Root

The application uses constructor-based dependency injection.

### 5.1 Main Responsibilities

`Main` has a deliberately small responsibility:

- Create `Scanner`.
- Construct `InputReader`.
- Construct `ConsolePrinter`.
- Request the main menu from `AppConfig`.
- Start the menu.
- Close the input resource.

It does not manually construct the repository and service graph.

### 5.2 AppConfig Responsibilities

`AppConfig.createMainMenu(...)` is the composition root.

It constructs and connects:

**Infrastructure dependencies**

- `ConnectionProvider` through `EnvConnectionProvider`
- `UuidGenerator`
- `PasswordHasher`
- `SimulatedPaymentGateway`

**Repository implementations**

- JDBC user and address repositories
- JDBC product and category repositories
- JDBC cart and order repositories
- JDBC payment and payment-confirmation repositories
- JDBC review and inventory repositories
- JDBC checkout and cancellation repositories

**Application services**

- Account-related services
- Catalog and inventory services
- Cart and order services
- Payment and review services
- Authorization policy

**CLI components**

- User, product, category, cart, and order CLI components
- Main menu

The resulting object graph is assembled in one explicit location.

### 5.3 Benefits

Centralized construction provides several benefits:

- Concrete implementations are selected in one place.
- Application entry-point code remains small.
- Dependencies are visible and easier to trace.
- Services can be instantiated independently in tests.
- Infrastructure implementation changes have a more localized impact.

## 6. Repository Abstraction and Persistence Separation

Repository interfaces define the data operations required by the application.

```text
repository/
    UserRepository.java
    ProductRepository.java
    OrderRepository.java
    ...

infrastructure/persistence/
    jdbc/
        JdbcUserRepository.java
        JdbcProductRepository.java
        JdbcOrderRepository.java
        ...
    memory/
        InMemoryUserRepository.java
        InMemoryProductRepository.java
        InMemoryCategoryRepository.java
        ...
```

This separation has two important effects.

First, application services can depend on repository contracts instead of JDBC details.

Second, alternative implementations can be used in tests without changing the service's public dependency type.

The in-memory repositories are not selected automatically at runtime. The current `AppConfig` explicitly constructs JDBC implementations for the application configuration.

## 7. Business Rules and Consistency Improvements

### 7.1 Order Status Transitions

Order status transitions are constrained by rules in the `Order` domain entity.

This prevents arbitrary status changes that could otherwise allow invalid order lifecycle operations.

The rules are covered by dedicated order tests.

### 7.2 Order Cancellation

Cancellation is separated into `OrderCancellationService` and `CancellationRepository`.

The JDBC cancellation implementation coordinates the related database changes in one database transaction:

- Checks the order state.
- Prevents repeated cancellation from restoring stock more than once.
- Restores product stock.
- Records inventory changes.
- Updates payment records when a successful payment requires a refund record.
- Updates the order status.
- Commits the transaction or rolls it back if an operation fails.

The repository implementation performs these database operations using a single database connection and transaction.

**Important limitation:** the refund operation currently updates payment records in the database. It is a simulated/database-recorded refund, not a real refund request sent to an external bank or payment provider.

A database transaction cannot guarantee atomicity across an external payment provider. A future real payment integration would require additional failure handling and consistency mechanisms.

### 7.3 Authorization

`AuthorizationPolicy` centralizes authorization decisions used by relevant application services.

This reduces duplicated authorization logic and makes access-control rules easier to maintain consistently.

### 7.4 Typed Exceptions

The application uses specific exception types for different failure categories:

- `ValidationException`
- `NotFoundException`
- `ConflictException`
- `UnauthorizedException`
- `PersistenceException`

This makes error classification more explicit than relying exclusively on generic exceptions.

## 8. Performance and Maintainability Improvements

### 8.1 Purchase Verification

`OrderRepository.hasUserPurchasedProduct(userId, productId)` uses an existence-oriented query when the application only needs to know whether a user has purchased a product.

The JDBC implementation uses SQL `EXISTS`, avoiding retrieval of complete order data for this check.

### 8.2 Batch Data Retrieval

Batch fetching was introduced for order items and review authors in relevant repository and service operations.

This reduces repeated database queries in those read paths.

### 8.3 Defensive Copying

Selected in-memory repository implementations use defensive copying to prevent callers from unintentionally changing stored objects through shared references.

Additional tests verify this behavior for relevant repositories.

### 8.4 Extensible Sorting and Menus

`ProductSortOption` provides comparator-based sorting behavior.

`MenuItem` represents menu actions and supports a more composable menu structure.

These changes reduce the need to place every behavior in centralized conditional logic.

## 9. Testing Strategy and Evidence

The test suite includes domain, service, repository, and persistence-related tests.

| Test area | Purpose |
|---|---|
| Domain tests | Verify entity and value-object rules, including order status transitions |
| Service tests | Verify application behavior, validation, authorization, and use-case outcomes |
| Repository tests | Verify persistence operations and repository-specific behavior |
| In-memory contract tests | Check that in-memory implementations respect repository expectations |
| Defensive-copying tests | Verify that stored objects are not unintentionally exposed through shared references |
| JDBC tests | Exercise database-backed repository behavior |
| Regression tests | Protect previously implemented behavior while responsibilities are refactored |

The test strategy supports the architectural changes by checking both business behavior and selected implementation contracts.

No claim of complete test coverage or formal verification is made.

## 10. Refactoring Commit Evidence

The following commits document the main steps of the architectural evolution.

| Commit | Change |
|---|---|
| `0587fa3` | `refactor: remove in-memory defaults from services` |
| `d321d00` | `refactor: inject infrastructure dependencies` |
| `a56be44` | `refactor: split product service responsibilities` |
| `cbd910c` | `refactor: split user service responsibilities` |
| `0ef1148` | `refactor: centralize authorization policy` |
| `a0871fb` | `refactor: split checkout payment and order services` |
| `cef8b15` | `feat: enforce order status transition rules` |
| `4bf97fe` | `fix: restore stock and refund payments on order cancellation` |
| `444d3a5` | `refactor: make sorting and menus extensible` |
| `15a51e9` | `test: enforce in-memory repository contracts` |
| `a2f84f5` | `perf: optimize product purchase verification` |
| `2101d98` | `perf: batch order items and review authors` |
| `a0860fb` | `refactor: introduce typed domain and persistence exceptions` |
| `b5ee99a` | `security: secure demo seeding and password reset tokens` |
| `4a25f90` | `fix: normalize address deletion and test service behavior` |
| `efbd14f` | `test: cover cart catalog and category services` |
| `269095c` | `refactor: centralize application dependency configuration` |

These commits provide a traceable history of the refactoring work, from dependency injection and service decomposition to testing, consistency, and configuration improvements.

## 11. Remaining Architectural Limitations

The current architecture has several areas that could be improved in future iterations:

1. **External payment integration:** payment initiation is represented through a `PaymentGateway` abstraction, but the current implementation is simulated. A production integration would need provider-specific error handling and reconciliation.
2. **External refund consistency:** cancellation records refund state in the database. If refunds are later performed through an external provider, a reliable cross-system workflow will be needed. A transactional outbox or another durable retry mechanism may be appropriate.
3. **Repository contract completeness:** contract tests cover selected in-memory repository behavior. Extending shared contract tests across all implementations would provide stronger evidence of consistent behavior.
4. **Service boundary review:** as the application grows, service responsibilities and coordination boundaries should be reviewed to prevent new large, multi-purpose services from emerging.
5. **Transaction boundary consistency:** database transaction ownership should remain explicit for use cases that update multiple related records.

These are future improvement opportunities, not claims that the current implementation already provides those capabilities.
