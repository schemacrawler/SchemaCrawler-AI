/*
 * SchemaCrawler AI
 * http://www.schemacrawler.com
 * Copyright (c) 2000-2027, Sualeh Fatehi <sualeh@hotmail.com>.
 * All rights reserved.
 * SPDX-License-Identifier: BUSL-1.1
 */

package schemacrawler.tools.ai.mcpserver;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ConfigurableApplicationContext;
import schemacrawler.schema.Catalog;
import schemacrawler.serialization.SnapshotFile;
import schemacrawler.tools.ai.functions.DiagramFunctionParameters.DiagramType;
import schemacrawler.tools.options.Config;
import schemacrawler.tools.options.ConfigUtility;
import us.fatehi.utility.datasource.DatabaseConnectionSource;

@DisplayName("MCP server on an offline snapshot")
public class McpServerOfflineTest {

  @TempDir private Path tempDir;

  @BeforeEach
  void setUp() {
    System.setProperty("server.port", "0");
  }

  @AfterEach
  void tearDown() {
    System.clearProperty("server.port");
  }

  @ParameterizedTest(name = "load-row-counts={0}")
  @ValueSource(booleans = {true, false})
  @DisplayName("Lint and diagram are offered and answer, and table sample is not offered")
  void lintAndDiagram(final boolean loadRowCounts) throws Exception {
    final Path snapshotFile = createSnapshot(loadRowCounts);

    final Config env = ConfigUtility.newConfig();
    env.put("SCHCRWLR_SERVER", "offline");
    env.put("SCHCRWLR_DATABASE", snapshotFile.toString());
    env.put("SCHCRWLR_MCP_SERVER_TRANSPORT", "http");

    try (final ConfigurableApplicationContext app =
        McpServerMain.startMcpServer(new SchemaCrawlerContext(env), new McpServerContext(env))) {
      final String port = app.getEnvironment().getProperty("local.server.port");
      final McpSyncClient client =
          McpClient.sync(
                  HttpClientStreamableHttpTransport.builder("http://localhost:" + port).build())
              .requestTimeout(Duration.ofSeconds(60))
              .build();
      try {
        client.initialize();

        final List<String> toolNames = client.listTools().tools().stream().map(Tool::name).toList();
        assertThat(toolNames, hasItems("lint", "diagram"));
        assertThat(toolNames, not(hasItem("table_sample")));

        final String lintReport = callTool(client, "lint", Map.of());
        if (loadRowCounts) {
          assertThat(lintReport, containsString("empty table"));
          assertThat(lintReport, not(containsString("row counts are not loaded")));
        } else {
          assertThat(lintReport, containsString("row counts are not loaded"));
        }

        for (final DiagramType diagramType : DiagramType.values()) {
          callTool(client, "diagram", Map.of("diagram_type", diagramType.name()));
        }
      } finally {
        client.closeGracefully();
      }
    }
  }

  @Test
  @DisplayName("A damaged snapshot is reported by name")
  void damagedSnapshot() throws Exception {
    final Path damagedFile = Files.writeString(tempDir.resolve("damaged.ser"), "not a snapshot");

    final Config env = ConfigUtility.newConfig();
    env.put("SCHCRWLR_SERVER", "offline");
    env.put("SCHCRWLR_DATABASE", damagedFile.toString());

    try (final SchemaCrawlerContext scContext = new SchemaCrawlerContext(env)) {
      final RuntimeException exception =
          assertThrows(RuntimeException.class, scContext::loadCatalog);
      assertThat(exception.getMessage(), containsString("damaged.ser"));
      assertThat(exception.getMessage(), containsString("is damaged, or is not a snapshot"));
    }
  }

  private String callTool(
      final McpSyncClient client, final String name, final Map<String, Object> arguments) {
    final CallToolResult result =
        client.callTool(CallToolRequest.builder(name).arguments(arguments).build());
    assertThat(name + " " + arguments, result.isError(), is(false));
    return ((TextContent) result.content().getFirst()).text();
  }

  private Path createSnapshot(final boolean loadRowCounts) throws Exception {
    final Config env = ConfigUtility.newConfig();
    env.put("SCHCRWLR_JDBC_URL", "jdbc:hsqldb:mem:offline_%s".formatted(loadRowCounts));
    if (loadRowCounts) {
      env.put("SCHCRWLR_ADDITIONAL_CONFIG", "{\"load-row-counts\": true}");
    }

    try (final SchemaCrawlerContext scContext = new SchemaCrawlerContext(env)) {
      final DatabaseConnectionSource connectionSource = scContext.buildConnectionSource();
      try (final Connection connection = connectionSource.get();
          final Statement statement = connection.createStatement()) {
        statement.execute("CREATE TABLE empty_table (id INTEGER PRIMARY KEY)");
        final Catalog catalog = scContext.loadCatalog();

        final Path snapshotFile = tempDir.resolve("snapshot.ser");
        new SnapshotFile(snapshotFile).save(catalog);
        return snapshotFile;
      }
    }
  }
}
