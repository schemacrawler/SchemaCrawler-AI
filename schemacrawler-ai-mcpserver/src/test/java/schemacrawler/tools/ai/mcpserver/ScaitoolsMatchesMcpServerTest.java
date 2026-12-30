/*
 * SchemaCrawler AI
 * http://www.schemacrawler.com
 * Copyright (c) 2000-2027, Sualeh Fatehi <sualeh@hotmail.com>.
 * All rights reserved.
 * SPDX-License-Identifier: BUSL-1.1
 */

package schemacrawler.tools.ai.mcpserver;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static schemacrawler.test.utility.DatabaseTestUtility.getCatalog;
import static schemacrawler.test.utility.DatabaseTestUtility.schemaCrawlerOptionsWithMaximumSchemaInfoLevel;
import static schemacrawler.tools.ai.utility.JsonUtility.mapper;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.ConfigurableApplicationContext;
import schemacrawler.test.utility.WithTestDatabase;
import schemacrawler.tools.ai.cli.ScaitoolsCommandLine;
import schemacrawler.tools.options.Config;
import schemacrawler.tools.options.ConfigUtility;
import schemacrawler.utility.SerializedCatalogUtility;
import tools.jackson.databind.JsonNode;

@DisplayName("scaitools gives the same results as the MCP server")
@WithTestDatabase
public class ScaitoolsMatchesMcpServerTest {

  private static final Map<String, Map<String, Object>> TOOL_CALLS =
      Map.ofEntries(
          Map.entry("about_database", Map.of()),
          Map.entry("describe_er_relationships", Map.of()),
          Map.entry("describe_routines", Map.of()),
          Map.entry("describe_tables", Map.of()),
          Map.entry("detect_clusters", Map.of()),
          Map.entry("diagram", Map.of("diagram_type", "MERMAID")),
          Map.entry("lint", Map.of()),
          Map.entry("list", Map.of()),
          Map.entry("list_members_of_tables", Map.of("member_type", "COLUMNS")),
          Map.entry("table_importance", Map.of()),
          Map.entry(
              "table_path",
              Map.of(
                  "source_table_name", ".*\\.BOOKAUTHORS", "target_table_name", ".*\\.AUTHORS")));

  private static final Pattern UUID_PATTERN =
      Pattern.compile("\\p{XDigit}{8}(-\\p{XDigit}{4}){3}-\\p{XDigit}{12}");
  private static final Pattern TIMESTAMP_PATTERN =
      Pattern.compile("\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}(:\\d{2}(\\.\\d+)?)?Z?");

  private static String normalize(final String result) {
    final String withoutUuids = UUID_PATTERN.matcher(result).replaceAll("<uuid>");
    return TIMESTAMP_PATTERN.matcher(withoutUuids).replaceAll("<timestamp>").strip();
  }

  @TempDir private Path tempDir;

  @BeforeEach
  void setUp() {
    System.setProperty("server.port", "0");
  }

  @AfterEach
  void tearDown() {
    System.clearProperty("server.port");
  }

  @Test
  @DisplayName("Every tool, on one snapshot")
  void compareEveryTool(final Connection connection) throws Exception {
    final Path snapshotFile = tempDir.resolve("snapshot.ser");
    try (final OutputStream out = new GZIPOutputStream(Files.newOutputStream(snapshotFile))) {
      SerializedCatalogUtility.saveCatalog(
          getCatalog(connection, schemaCrawlerOptionsWithMaximumSchemaInfoLevel), out);
    }

    final Config env = ConfigUtility.newConfig();
    env.put("SCHCRWLR_SERVER", "offline");
    env.put("SCHCRWLR_DATABASE", snapshotFile.toString());
    // scaitools always loads everything the snapshot holds
    env.put("SCHCRWLR_INFO_LEVEL", "maximum");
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

        // The health tool is about the server, so scaitools does not have it
        final List<String> serverTools =
            client.listTools().tools().stream()
                .map(Tool::name)
                .filter(name -> !"mcp-server-health".equals(name))
                .toList();
        assertThat(scaitoolsToolNames(), containsInAnyOrder(serverTools.toArray()));
        assertThat(serverTools, containsInAnyOrder(TOOL_CALLS.keySet().toArray()));

        for (final Map.Entry<String, Map<String, Object>> toolCall : TOOL_CALLS.entrySet()) {
          final String toolName = toolCall.getKey();
          final CallToolResult serverResult =
              client.callTool(
                  CallToolRequest.builder(toolName).arguments(toolCall.getValue()).build());
          assertThat(toolName, serverResult.isError(), is(false));
          final String expected = ((TextContent) serverResult.content().getFirst()).text();

          final Path argumentsFile = tempDir.resolve(toolName + ".json");
          Files.writeString(argumentsFile, mapper.writeValueAsString(toolCall.getValue()));
          final String actual =
              scaitools(
                  "--snapshot-file",
                  snapshotFile.toString(),
                  "--tool",
                  toolName,
                  "--tool-arguments",
                  argumentsFile.toString());

          assertThat(toolName, normalize(actual), is(normalize(expected)));
        }
      } finally {
        client.closeGracefully();
      }
    }
  }

  private String scaitools(final String... args) throws IOException {
    final PrintStream systemOut = System.out;
    final ByteArrayOutputStream out = new ByteArrayOutputStream();
    final StringWriter err = new StringWriter();
    final int exitCode;
    try {
      System.setOut(new PrintStream(out, true, UTF_8));
      exitCode = new ScaitoolsCommandLine(new PrintWriter(err)).execute(args);
    } finally {
      System.setOut(systemOut);
    }
    assertThat(err.toString(), exitCode, is(0));
    return out.toString(UTF_8);
  }

  private List<String> scaitoolsToolNames() throws IOException {
    final List<String> names = new ArrayList<>();
    for (final JsonNode tool : mapper.readTree(scaitools("--list-tools")).path("tools")) {
      names.add(tool.path("name").asString());
    }
    return names;
  }
}
