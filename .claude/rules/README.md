# Claude Code Rules

Reusable coding standards for AI-assisted development.

## Structure

| File | Scope | When to Include |
|------|-------|-----------------|
| `general.md` | Any language | Always |
| `testing.md` | Any language | Always |
| `java.md` | Java 17+ | Java projects |
| `lombok.md` | Java + Lombok | Java projects using Lombok |
| `spring-boot.md` | Spring Boot 3.x | Spring projects |
| `spring-testing.md` | Spring Boot tests | Spring projects |
| `spring-graphql.md` | Spring GraphQL | GraphQL projects |
| `git-conventions.md` | Git workflows | Always |

## Usage

### Per-Project
Copy relevant files to `.claude/rules/` in your project:

```
.claude/
  rules/
    general.md
    testing.md
    java.md
    spring-boot.md
```

### Global (User-Level)
Place in `~/.claude/rules/` for cross-project defaults.

Project rules override global rules.

## Path Filtering

Files with `paths:` frontmatter only trigger for matching file patterns:

```yaml
---
paths:
  - "src/**/*.java"
---
```

This means `spring-graphql.md` rules only fire when editing GraphQL-related files.

## Customization

These are starting points. Adjust to your preferences:

- Remove sections that don't match your style
- Add project-specific conventions
- Strengthen or relax rules based on team norms

## Philosophy

1. **Executable documentation** - Rules are enforced, not just documented
2. **Scope-limited** - Rules fire only where relevant (via `paths:`)
3. **Layered** - General → Language → Framework → Domain
4. **Opinionated but not dogmatic** - Strong defaults, room to override
