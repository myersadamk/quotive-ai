# AI Collaboration Context

This file demonstrates how I structure context for AI-assisted development. It's read automatically by Claude Code at session start, providing the baseline understanding needed for productive collaboration with minimal context overhead.

## Philosophy

**Executable documentation over hopeful conventions.** Rather than documenting standards and hoping AI follows them, I encode them as `.claude/rules/` files that trigger based on file patterns. The AI receives relevant rules *as it edits*, not as background reading it might forget.

**Layered context.** This file provides project-level orientation. Rules provide pattern-level guidance. The code itself is the source of truth. Each layer has a job; none tries to do everything.

**Structured for discovery.** AI assistants work best when they can quickly locate what they need. Package structure, naming conventions, and this file are all optimized for "land and orient" — an AI (or human) new to the codebase should understand the shape within minutes.

## Project Context

**What this is:** Quote categorization using local LLM + semantic search. The interesting parts are the labeling pipeline (parallel orchestration, filter chains for LLM output validation) and the taxonomy system (dynamic growth with semantic deduplication).

**Stack:** Java 21, Spring Boot 3.x, jOOQ, GraphQL, PostgreSQL + pgvector, Ollama

**Package structure:**
```
api/adapter/     → REST and GraphQL controllers (thin)
api/             → Service orchestration
domain/          → Business logic (labeling, taxonomy, embeddings)
data/            → jOOQ repositories
```

**Dependency flow:** `adapters → api → domain → data`

## Rules System

Code standards live in `.claude/rules/`. Each file has a `paths:` frontmatter that scopes when it activates:

| File | Triggers On | Purpose |
|------|-------------|---------|
| `general.md` | All files | Language-agnostic patterns |
| `java.md` | `src/**/*.java` | Java 17+ idioms |
| `spring-boot.md` | `src/**/*.java` | Spring patterns |
| `spring-testing.md` | `src/test/**/*.java` | Test conventions |
| `spring-graphql.md` | `src/**/graphql/**` | GraphQL + DataLoader |
| `git-conventions.md` | All files | Commit format, PR structure |

This means GraphQL rules don't clutter context when editing repository code, and test conventions only appear when writing tests.

## Commands

```bash
./gradlew build                        # Build
./gradlew test                         # Test
./gradlew spotlessApply                # Format
./gradlew generateJooqWithTestcontainers  # Regenerate jOOQ after schema changes
```

## Key Entry Points

For understanding the codebase, start here:

- **Labeling pipeline:** `domain/label/Labeler.java` → `QuoteLabelingService.java`
- **Filter chain:** `domain/label/filter/LabelResponseFilterPipeline.java`
- **GraphQL API:** `api/adapter/graphql/controller/QuoteQueryController.java`
- **DataLoader pattern:** `api/adapter/graphql/dataloader/QuoteBatchLoader.java`

---

*This context file is part of an archived project demonstrating AI-assisted development patterns.*
