# General Programming Principles

Language-agnostic patterns that apply across codebases.

## Error Handling

### Narrow Try Block Scope
Only guard code that realistically throws. Over-guarding masks bugs:

```
// GOOD: narrow scope, only guard the external call
results = externalService.call(request)  // guarded
return results.map(transform)            // not guarded - bugs surface

// BAD: greedy try block hides bugs in transform logic
try {
    results = externalService.call(request)
    return results.map(transform)  // bug here gets swallowed
} catch (Exception e) {
    throw new DomainException("Failed to fetch")  // misleading
}
```

### Result Types for Expected Failures
For operations that can fail in expected ways, use result types with explicit error fields rather than exceptions:

```
ProcessingResult {
    entityId
    timestamp
    data (nullable)
    error (nullable)
    errorDetail (nullable)

    isSuccess() { return error == null }

    static failure(id, error, detail) { ... }
}
```

Reserve exceptions for truly exceptional conditions.

### Domain Error Enums
Constrain error types to known failure modes:

```
ProcessingError {
    TIMEOUT("External call exceeded timeout")
    PARSE_FAILED("Failed to parse response")
    CONNECTION_ERROR("Connection failed")
}
```

## Constants and Magic Values

Declare constants for repeated values. Avoid re-instantiating objects:

```
// GOOD: constant declared once
HIGH_CONFIDENCE_THRESHOLD = 0.9
if (confidence >= HIGH_CONFIDENCE_THRESHOLD) { ... }

// BAD: magic number, re-instantiated on every call
if (confidence >= 0.9) { ... }
```

## Time and Testability

Inject clock/time abstractions instead of calling system time directly:

```
// GOOD: injectable, testable
class MyService {
    constructor(clock) { this.clock = clock }

    process() {
        timestamp = this.clock.now()  // mockable in tests
    }
}

// BAD: untestable, couples to system time
process() {
    timestamp = Date.now()  // cannot mock
}
```

## Logging

### Structured Arguments
Use structured key-value pairs, not string concatenation:

```
// GOOD: structured, queryable
log.error("Processing failed", { entityId: id, batchSize: 10 }, exception)

// BAD: string concatenation, hard to parse
log.error("Failed to process " + id + " in batch of " + size)
```

### Exception Chaining
Always supply exceptions as the final argument to preserve stack traces.

## Validation Boundaries

Validate inputs at public API boundaries; trust internal code:

```
// At API edge - validate
save(entity) {
    requireNonNull(entity)
    requireNonNull(entity.id)
    // internal methods can skip validation
}
```

Fail fast at edges, not deep in the call stack.
