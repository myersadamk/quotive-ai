# Testing Principles

Patterns for writing maintainable, valuable tests.

## Tests Are Non-Negotiable

- Every implementation must include tests - unit tests minimally, integration tests ideally
- Tests are part of the implementation, not a separate phase
- No commit is complete without corresponding test coverage

## Test Structure

### Behavior-Driven Naming
Test names should describe behavior, not implementation:

```
// GOOD: describes behavior
shouldReturnEmptyWhenNoResultsExist
shouldThrowWhenInputIsInvalid
shouldRetryOnTransientFailure

// BAD: describes implementation
testFindRandom
testConstructor
test1
```

### Given-When-Then
Structure tests with clear phases:

```
// Given: setup preconditions
repository.save(testEntity)

// When: execute behavior under test
result = service.process(testEntity.id)

// Then: verify outcomes
assertThat(result.status).isEqualTo(SUCCESS)
```

### Nested Grouping
Group related tests by scenario:

```
class ServiceTest {
    class WhenProcessingValidInput {
        shouldReturnSuccess() { ... }
        shouldPersistResult() { ... }
    }

    class WhenProcessingInvalidInput {
        shouldReturnError() { ... }
        shouldNotPersist() { ... }
    }
}
```

### Single Behavior Per Test
Each test should verify exactly one behavior. Multiple assertions are fine if they verify aspects of the same behavior.

## Test Setup

### Minimal Setup
Keep setup minimal - only what varies per test class:

```
// GOOD: setup only what's needed
beforeEach() {
    resetMocks()
    testEntity = createTestEntity()
}

// BAD: kitchen sink setup
beforeEach() {
    // 50 lines of setup most tests don't need
}
```

### No Manual Cleanup
Tests should be transactional or isolated. Never manually delete test data:

```
// BAD: manual cleanup
afterEach() {
    repository.deleteAll()  // fragile, order-dependent
}

// GOOD: automatic rollback via test framework
@Transactional  // or equivalent isolation
```

## Mocking Discipline

### Prefer Specific Values
Avoid overusing `any()` matchers - they reduce test value:

```
// GOOD: verifies actual input
when(service.find("exact-id")).thenReturn(result)

// BAD: matches anything, doesn't verify input
when(service.find(any())).thenReturn(result)
```

Use matchers only when the exact value is truly unknowable (random values, timestamps).

### Capture Complex Arguments
Use argument captors for assertions on complex or dynamic inputs:

```
verify(service).save(captor.capture())
assertThat(captor.getValue().status).isEqualTo(PENDING)
assertThat(captor.getValue().items).hasSize(3)
```

If you capture an argument, assert something about it.

### No Lenient Stubbing
Each test must explicitly set up only the interactions it uses. Unused stubs indicate test smell.

## Avoid in Tests

- `private` on test methods/fields - redundant noise
- Shared mutable state between tests
- Sleep/delays for async - use proper synchronization
- Testing implementation details - test behavior
