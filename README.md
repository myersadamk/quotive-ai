# Quotive AI (Archived)

Intelligent quote categorization using local LLM + semantic search.

This project explored dynamic taxonomy growth, LLM output validation via filter chains, and semantic deduplication with pgvector. Built as a learning exercise in AI-assisted data pipelines.

## Technical Highlights

- **Labeling orchestration** — Parallel batch processing with configurable concurrency and per-batch taxonomy refresh
- **Prompt strategy pattern** — Fixed vocabulary vs. growable vocabulary with automatic value acceptance
- **Filter pipeline** — Chain of responsibility for LLM response validation, normalization, and semantic deduplication
- **DataLoader pattern** — Batch loading preventing N+1 queries in GraphQL resolvers
- **Comprehensive testing** — 104 test classes covering unit and integration layers with TestContainers

## Stack

Java 21 · Spring Boot 3.x · jOOQ · GraphQL · PostgreSQL + pgvector · Ollama

## Architecture

```
REST/GraphQL Adapters
        ↓
   API Services (orchestration)
        ↓
   Domain Services (business logic)
        ↓
   Repositories (jOOQ)
        ↓
   PostgreSQL + pgvector
```

Key domain concepts:
- **Labeler** — Atomic labeling of a single quote against a single taxonomy pillar
- **QuoteLabelingService** — Orchestrates batch labeling with parallel execution
- **LabelResponseFilterPipeline** — Validates and normalizes LLM responses before persistence
- **RuntimeTaxonomy** — In-memory representation of allowed label values, refreshed per batch

---

*This project is archived and not actively maintained.*
