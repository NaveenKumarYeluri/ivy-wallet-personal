# CLAUDE.md

@AGENTS.md

## Quick Notes for Claude Code

- Read [`AGENTS.md`](AGENTS.md) first for repo layout, build/CI commands, conventions, security rules, and known open audit items.
- Builds run on GitHub Actions (`.github/workflows/apk.yml`) with JDK 21 — check whether `java` is installed before running `./gradlew`.
- Verify string resource references exist in the right module before committing (CI compiles Release with R8 minification enabled).
- Keep commits focused (one bug/feature per commit) using Conventional Commit format.
