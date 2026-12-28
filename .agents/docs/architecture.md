# Architecture

## Modules

| Module | Purpose |
|--------|---------|
| `schemacrawler-ai-mcpserver` | Spring Boot MCP server exposing functions as tools and prompts |
| `schemacrawler-ai-distrib` | Distribution lib and bin packages |
| `schemacrawler-ai-verify` | Docker image verification, run with `-Dverify` |

## Functions

The `FunctionDefinition` plugin system and the built-in introspection functions are in the open-source `schemacrawler-ai-tools` module of the SchemaCrawler repository. The server depends on the released jar, with the version managed by `schemacrawler-library-bom`.

Each AI-callable function is three classes in `schemacrawler.tools.ai.functions`: `{Name}FunctionDefinition` (metadata and JSON schema, creates the executor), `{Name}FunctionParameters` (input model) and `{Name}FunctionExecutor` (runs against a `Catalog`). The base class is `AbstractFunctionDefinition<P>`.

Register a function in `META-INF/services/schemacrawler.tools.ai.tools.FunctionDefinition`; `FunctionDefinitionRegistry` loads it through `ServiceLoader`. Names are converted to `snake_case` for MCP.

## MCP Server

Built with Spring Boot 4 and Spring AI (`spring-ai-starter-mcp-server-webmvc`).

| Class | Role |
|-------|------|
| `McpServerMain` | Entry point |
| `McpServerInitializer` | Context initialization and error state |
| `McpServerContext` | Transport type and excluded tools |
| `SchemaCrawlerContext` | Database connection and options from the environment |
| `ToolProvider` | Registers tools with `@McpTool` |
| `PromptProvider` | Prompt templates |
| `DatabaseConnectionService` | JDBC connection lifecycle |

If the database connection cannot be established, the server stays up and every tool returns a descriptive error.
