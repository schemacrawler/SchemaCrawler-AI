# AGENTS.md — SchemaCrawler-AI

Exposes SchemaCrawler's database schema discovery to AI agents as an MCP (Model Context Protocol) server.

**License:** BUSL-1.1; production use needs a separate commercial agreement.

## Build

Run `mvn clean verify` (Java 21). Add `-Dverify` for Docker image verification.

## Working Rules

- State assumptions. If the request is unclear or has several readings, ask. Say so if there is a simpler approach.
- Write the minimum code that solves the problem: no unrequested features, abstractions, configurability or handling of impossible cases.
- Change only what the request needs, in the existing style. Remove what your change orphans; mention other dead code without deleting it.
- Define how you will check success (usually a test), state a brief plan for multi-step work, and verify before finishing.

## Always

- Never use `var`; declare the actual Java type.
- Import classes instead of using fully qualified names, unless two names clash in the file.
- Format Java with Google Java style.
- In Markdown, keep each paragraph on a single line.

## More

- [Architecture](.agents/docs/architecture.md): modules, functions, MCP server
- [Configuration](.agents/docs/configuration.md): environment variables
- [Java style](.agents/docs/java-style.md): code conventions
- [Testing](.agents/docs/testing.md): frameworks and test database
