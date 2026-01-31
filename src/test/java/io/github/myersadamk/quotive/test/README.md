# Test Infrastructure

Reusable test slice patterns for Spring Boot + jOOQ + TestContainers.

## Annotations

### @DataJooqTest

Minimal slice for repository/data layer tests.

**Loads:** DataSource, Flyway, jOOQ DSLContext, fixed Clock
**Does not load:** Web layer, GraphQL, services, controllers

**Usage:**
```java
@DataJooqTest
@Import(QuoteRepository.class)
class QuoteRepositoryTest {
    @Autowired QuoteRepository repository;
    @Autowired DSLContext dsl;  // Available for test setup
}
```

### @GraphQlIntegrationTest

Full-stack integration tests via GraphQL.

**Loads:** Full Spring Boot context + GraphQlTester
**Use when:** Testing end-to-end request/response through GraphQL API

**Usage:**
```java
@GraphQlIntegrationTest
class QuoteQueryIntegrationTest {
    @Autowired GraphQlTester graphQlTester;
    @Autowired QuoteRepository quoteRepository;  // For test setup
}
```

## Key Annotations Explained

### @ServiceConnection

Spring Boot 3.1+. Automatically:
1. Extracts connection properties from TestContainers container
2. Creates configured DataSource bean
3. Triggers Flyway, jOOQ autoconfiguration

### @Testcontainers

JUnit 5 extension managing container lifecycle.

### @Transactional (on tests)

Wraps each test in transaction, rolls back after. No manual cleanup needed.

### @SpringBootTest(classes = {...})

Restricts which configurations load. Used by @DataJooqTest for minimal context.

## Fixed Clock

All data layer tests use a fixed clock for deterministic timestamps:

```java
JooqTestConfiguration.TEST_TIME  // 2025-01-01T00:00:00Z
```

## Choosing the Right Slice

| Testing... | Use |
|------------|-----|
| Single repository | `@DataJooqTest` + `@Import` |
| Multiple repositories | `@DataJooqTest` + `@Import({...})` |
| GraphQL end-to-end | `@GraphQlIntegrationTest` |
| REST controller | `@WebMvcTest` (Spring built-in) |

## Container Configuration

Tests use a singleton PostgreSQL container with pgvector enabled. Configure
Podman/Docker in `~/.testcontainers.properties`:

```properties
testcontainers.reuse.enable=true
docker.host=unix:///path/to/podman.sock  # For Podman users
```
