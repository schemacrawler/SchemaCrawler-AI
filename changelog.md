# SchemaCrawler AI Change History

SchemaCrawler AI release notes.


<a name="v18.1.1-1"></a>
## v18.1.1-1

- Remove MCP resource and resource-template endpoints


<a name="v18.1.0-1"></a>
## v18.1.0-1

- Remove the `SCHCRWLR_OFFLINE_DATABASE` setting; to use an offline catalog snapshot, set `SCHCRWLR_SERVER` to `offline` and `SCHCRWLR_DATABASE` to the snapshot path


<a name="v18.0.5-1"></a>
## v18.0.5-1

- Add the terms used by each table to the `table_importance` tool result when the schema vocabulary is trusted
- Build the importance model and the schema vocabulary once at startup, instead of building the vocabulary separately
- Add a `TERMS` value to the `describe_tables` description scope, to return the terms used by each table when the schema vocabulary is trusted
- Include the terms used by a table in the per-table details resource when the schema vocabulary is trusted
- Add the terms used by the members of each cluster to the `detect_clusters` tool result when the schema vocabulary is trusted
- Rename the `objects` field of terms in tool results and instructions to `count`, with `TermUsage` replacing `TermDocument`
- Remove the `stem` field from the terms in the `table_importance` tool result, so that all terms have a `word` and a `count`


<a name="v18.0.4-1"></a>
## v18.0.4-1

- Update to Spring AI 2.1.0 and Spring Boot 4.2.0
- Refactor tool call logging to use the logger pattern
- Remove unused SQL table extraction utility
- Update release workflows and Docker MCP registry branch


<a name="v18.0.3-1"></a>
## v18.0.3-1

- Attest Docker releases
- Update build and release workflows


<a name="v18.0.2-1"></a>
## v18.0.2-1

- Report packaged Git commit and commit time in startup diagnostics
- Remove stack traces from exception notifications


<a name="v18.0.1-1"></a>
## v18.0.1-1

- Isolate each function invocation's catalog selection, selected ER model, and
  result construction so concurrent calls do not leak selection-dependent
  state
- Preserve baseline catalog model


<a name="v17.15.7-1"></a>
## Release 17.15.7-1 - 2026-09-29

- Add optional `SCHCRWLR_DATABASE_ALIAS` and `SCHCRWLR_DATABASE_DESCRIPTION` settings for identifying database servers in MCP instructions and results
- Add compact `database_server` identity blocks to function tool results, containing `alias` and `database_product` when available
- Change `describe_er_relationships` to return a JSON object containing a `relationships` array
- Document the removal of `db` from `describe_tables` and `describe_routines`; use the `database_server.database_product` identity instead


<a name="v17.15.2-1"></a>
## Release 17.15.2-1 - 2026-09-10

- Test CI/CD pipeline


<a name="v17.15.0-1"></a>
## Release 17.15.0-1 - 2026-09-06

- Add `table_importance`, `table_path`, and `detect_clusters` tools for schema
  importance analysis, table relationship paths, and cached schema-community
  discovery
- Rename `describe_entities` to `describe_er_entities` and
  `describe_relationships` to `describe_er_relationships` to distinguish
  conceptual ER-model descriptions from physical schema descriptions
- Remove the redundant `describe_er_entities` tool; use
  `describe_tables` for entity types, including bridge-table classification
- Rename `list_across_tables` to `list_members_of_tables` and clarify tool and
  parameter descriptions to help AI agents select the appropriate tool


<a name="v17.14.0-1"></a>
## Release 17.14.0-1 - 2026-08-21

- Move title moved into SchemaCrawlerOptions, from OutputOptions
- Rename database server information to about, and add schema stats


<a name="v17.11.4-3"></a>
## Release 17.11.4-3 - 2026-06-30

- Rename database server function
- Return primary keys in table description by default


<a name="v17.11.4-2"></a>
## Release 17.11.4-2 - 2026-06-28

- Support configured log levels in Spring Boot and Spring AI logging


<a name="v17.11.4-1"></a>
## Release 17.11.4-1 - 2026-06-24

- Fix serialization and deserialization issues, for use with serialization format "ser" and "offline" connections


<a name="v17.11.3-2"></a>
## Release 17.11.3-2 - 2026-06-22

- Make JSON returned by tools more usable by AI agents


<a name="v17.11.3-1"></a>
## Release 17.11.3-1 - 2026-06-12

- Update to Spring AI 2.0.0 GA
- Correct cardinality display in Mermaid diagrams


<a name="v17.11.2-2"></a>
## Release 17.11.2-2 - 2026-05-31

- Add annotations for tools so clients can run read-only tools without prompting
- Remove use of deprecated methods


<a name="v17.11.2-1"></a>
## Release 17.11.2-1 - 2026-05-31

- Refactor object to string, and produce valid JSON logs
- Upgrade to Spring AI 2.0.0 M8


<a name="v17.11.1-1"></a>
## Release 17.11.1-1 - 2026-05-08

- Handle bridge tables and views better in catalogs and ER models
- Upgrade to Spring AI 2.0.0-M6
- Follow SchemaCrawler release


<a name="v17.11.0-2"></a>
## Release 17.11.0-2 - 2026-05-05

- Add metadata in response with MIME type and rendering hints


<a name="v17.11.0-1"></a>
## Release 17.11.0-1 - 2026-04-30

- Follow SchemaCrawler release
- Upgrade to Spring AI 2.0.0-M5


<a name="v17.10.2-1"></a>
## Release 17.10.2-1 - 2026-04-20

- Allow additional diagrams to be run from the command-line using Velocity templates
- Add support for [QuickDBD](https://www.quickdatabasediagrams.com/) diagrams
- Change Mermaid diagram to be a true ER diagram rather than a schema diagram
- Seal interfaces, and reduce reliance on reflection


<a name="v17.10.1-1"></a>
## Release 17.10.1-1 - 2026-04-12

- Follow SchemaCrawler release


<a name="v17.10.0-1"></a>
## Release 17.10.0-1 - 2026-04-03

- Follow SchemaCrawler release


<a name="v17.9.0-1"></a>
## Release 17.9.0-1 - 2026-03-28

- Follow SchemaCrawler release


<a name="v17.8.1-1"></a>
## Release 17.8.1-1 - 2026-03-19

- Follow SchemaCrawler release


<a name="v17.8.0-1"></a>
## Release 17.8.0-1 - 2026-03-14

- Follow SchemaCrawler release


<a name="v17.7.0-1"></a>
- Do not include tools that need a connection, if no connection is available


<a name="v17.4.0-1"></a>
## Release 17.4.0-1 - 2026-01-16

- Fix Docker image by reverting back to Spring AI 1
- Add a test to ensure that the Docker image works, by running the image in Testcontainers
- Add ER modeling information - entity types and foreign key cardinality - to schema information returned by functions


<a name="v17.1.7-3"></a>
## Release 17.1.7-3 - 2025-12-12

- Remove playground code


<a name="v17.1.7-2"></a>
## Release 17.1.7-2 - 2025-12-12

- Update to Spring AI 2 (which uses Spring Boot 4)


<a name="v17.1.7-1"></a>
## Release 17.1.7-1 - 2025-11-29

- Update Jackson patch version
- Update copyright year to 2026


<a name="v17.1.6-2"></a>
## Release 17.1.6-2 - 2025-11-23

- Add ability to generate Graphviz diagrams


<a name="v17.1.6-1"></a>
## Release 17.1.6-1 - 2025-11-20

- Support Jackson 3


<a name="v17.1.5-3"></a>
## Release 17.1.5-3 - 2025-11-16

- Update to use Spring AI 1.1.0 GA


<a name="v17.1.5-2"></a>
## Release 17.1.5-2 - 2025-11-14

- Add tool to generate database diagrams
- Update tool descriptions


<a name="v17.1.5-1"></a>
## Release 17.1.5-1 - 2025-11-11

- Update Spring AI dependencies


<a name="v17.1.4-1"></a>
## Release 17.1.4-1 - 2025-11-02

- Build against latest SchemaCrawler version
- Allow tools to be excluded


<a name="16.29.1-1"></a>
## Release 16.29.1-1 - 2025-09-29

- Remove "aichat" command


<a name="v16.28.2-2"></a>
## Release 16.28.2-2 - 2025-09-25

- Add prompts


<a name="v16.28.2-1"></a>
## Release 16.28.2-1 - 2025-09-19

- Support streamable HTTP protocol for MCP Server
- Publish MCP resources for database object metadata


<a name="v16.28.1-2"></a>
## Release 16.28.2-2 - 2025-09-17

- Add tags to publish to https://github.com/modelcontextprotocol/registry/


<a name="v16.28.1-1"></a>
## Release 16.28.2-2 - 2025-09-16

- Refactor code to make it more idiomatic in the Spring Frameork
- Format tool error messages in JSON


<a name="v16.27.2-1"></a>
## Release 16.27.2-1 - 2025-09-03

- Allow MCP Server to be started entirely from environmental variables
- Start MCP Server in an error state if a database connection cannot be made


<a name="v16.27.1-1"></a>
## Release 16.27.1-1 - 2025-08-25

- Show objects referenced by routines
- Add lint function to MCP server (and remove it from 'aichat')
- Add table-sample function to MCP server
- Show remarks and data types wherever possible
- Add function for getting database server information
- Create a new connection from the pool for every tool execution


<a name="v16.26.3-4"></a>
## Release 16.26.3-4 - 2025-08-04

- Use later version of Spring AI and Spring Boot
- Refactor health endpoint to show uptime


<a name="v16.26.3-3"></a>
## Release 16.26.3-3 - 2025-07-15

- Make `--transport` required, with no defaults
- Fix shell script for Docker MCP Catalog
- Add logging for stdio transport


<a name="v16.26.3-4"></a>
## Release 16.26.3-2 - 2025-07-15

- Add additional tests, and fix startup issues


<a name="v16.26.3-1"></a>
## Release 16.26.3-1 - 2025-07-14

- Move compact catalog to SchemaCrawler AI
- Update copyright notices and license to EPL 2.0
- Add a new `--transport` command-line switch, and default to `stdio`
- Add a new "schemacrawler-aichat" module to further organize code
- Add new Docker image endpoint to allow start from Docker MCP Registry
