# Git Conventions

Optimized for AI-assisted workflows where context discovery is critical.

## Commit Message Format

```
<type>(<scope>): <description>

[body - what and why]

[footer]
Plan: <link or path to design doc>
Model: <model name>
Co-Authored-By: <model> <noreply@anthropic.com>
```

### Types
| Type | Use |
|------|-----|
| `feat` | New feature |
| `fix` | Bug fix |
| `refactor` | Code change that neither fixes nor adds |
| `chore` | Maintenance (deps, config, tooling) |
| `docs` | Documentation only |
| `test` | Adding or updating tests |
| `perf` | Performance improvement |

### Scope
Optional, indicates area of change: `api`, `auth`, `data`, `ui`, etc.

### Examples

**Feature with plan reference:**
```
feat(api): add entity search endpoint

Implements full-text search with pagination.
Returns ranked results by relevance score.

Plan: docs/plans/2024-01-20-search-design.md
Model: Claude Sonnet 4
Co-Authored-By: Claude Sonnet 4 <noreply@anthropic.com>
```

**Bug fix:**
```
fix(auth): prevent context leakage between requests

UserFilter was not clearing MDC in finally block,
causing userId to leak to subsequent requests.

Model: Claude Sonnet 4
Co-Authored-By: Claude Sonnet 4 <noreply@anthropic.com>
```

**Chore:**
```
chore: update dependencies for security patches

Model: Claude Haiku 3.5
Co-Authored-By: Claude Haiku 3.5 <noreply@anthropic.com>
```

## Branch Naming

```
<type>/<short-description>
```

Examples:
- `feat/entity-search`
- `fix/auth-context-leak`
- `chore/dependency-updates`
- `refactor/validation-pipeline`

## Pull Request Structure

### Context Bootstrap
Files an AI should read first to understand this work. Priority ordered:

```markdown
**Read first:**
- `docs/plans/2024-01-20-feature-design.md`
- `src/main/java/.../FeatureService.java`

**Related artifacts:**
- Issue #42
- Previous PR #38
```

### Scope: Done vs NOT Done
Explicitly state what was deferred:

```markdown
### Done
- Added search endpoint
- Integrated with existing pagination

### Explicitly NOT Done
- Caching layer (deferred to #45)
- Admin UI for search tuning (out of scope)
- Cross-language search (future consideration)
```

This prevents future sessions from:
- Re-proposing rejected approaches
- Implementing out-of-scope additions
- Missing intentional omissions

## Model Attribution

Always include the model that contributed:
- Commit footer: `Model: Claude Sonnet 4`
- PR body: Model Attribution section
- Co-author line: enables GitHub contribution tracking

This creates an audit trail of AI contributions.
