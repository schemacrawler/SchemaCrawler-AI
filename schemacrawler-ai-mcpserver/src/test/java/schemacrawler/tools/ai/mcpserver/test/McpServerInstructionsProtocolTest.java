/*
 * SchemaCrawler AI
 * http://www.schemacrawler.com
 * Copyright (c) 2000-2027, Sualeh Fatehi <sualeh@hotmail.com>.
 * All rights reserved.
 * SPDX-License-Identifier: BUSL-1.1
 */

package schemacrawler.tools.ai.mcpserver.test;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.CoreMatchers.startsWith;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.InitializeResult;
import io.modelcontextprotocol.spec.McpSchema.Prompt;
import io.modelcontextprotocol.spec.McpSchema.ReadResourceRequest;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import schemacrawler.test.utility.crawl.LightCatalogUtility;
import schemacrawler.tools.ai.mcpserver.McpServerInitializer;
import schemacrawler.tools.ai.mcpserver.McpServerMain.McpServer;
import schemacrawler.tools.ai.mcpserver.McpServerTransportType;
import schemacrawler.tools.ai.utility.JsonUtility;
import tools.jackson.databind.JsonNode;
import us.fatehi.test.utility.TestObjectUtility;
import us.fatehi.utility.datasource.DatabaseConnectionSources;

public class McpServerInstructionsProtocolTest {

  @Test
  public void clientReceivesInstructions() {
    final McpServerInitializer initializer =
        new McpServerInitializer(
            LightCatalogUtility.lightCatalog(),
            DatabaseConnectionSources.fromConnection(TestObjectUtility.mockConnection()),
            McpServerTransportType.http,
            Collections.singletonList("about_database"),
            "",
            "");

    try (final ConfigurableApplicationContext app =
        new SpringApplicationBuilder(McpServer.class)
            .initializers(initializer)
            .profiles(McpServerTransportType.http.name())
            .properties("server.port=0")
            .run()) {

      final String port = app.getEnvironment().getProperty("local.server.port");
      final McpSyncClient client =
          McpClient.sync(
                  HttpClientStreamableHttpTransport.builder("http://localhost:" + port).build())
              .requestTimeout(Duration.ofSeconds(30))
              .build();
      try {
        final InitializeResult result = client.initialize();

        assertThat(result.serverInfo().name(), is("schemacrawler_ai_mcpserver"));
        assertThat(result.instructions(), startsWith("# Database Server Description"));
        assertThat(result.instructions(), containsString("Start here"));
        assertThat(result.instructions(), containsString("`list_members_of_tables`"));
        assertThat(client.listResources().resources(), hasSize(0));
        assertThat(client.listResourceTemplates().resourceTemplates(), hasSize(0));
        assertThat(
            client.listPrompts().prompts().stream().map(Prompt::name).toList(),
            hasItems("database-expert", "sql-query-assistant"));
        assertThrows(
            RuntimeException.class,
            () ->
                client.readResource(
                    ReadResourceRequest.builder("urn:dbcatalog:v1:_:table:_/PUBLIC/BOOKS")
                        .build()));
        assertThat(
            client.listTools().tools().stream()
                .filter(tool -> "about_database".equals(tool.name()))
                .count(),
            is(1L));

        final CallToolResult aboutDatabase =
            client.callTool(
                CallToolRequest.builder("about_database")
                    .arguments(Collections.emptyMap())
                    .build());
        assertThat(aboutDatabase.isError(), is(false));
        final JsonNode response =
            JsonUtility.mapper.readTree(((TextContent) aboutDatabase.content().getFirst()).text());
        final JsonNode databaseServer = response.get("database_server");
        assertThat(databaseServer.get("alias").toString(), is(not(emptyString())));
        assertThat(databaseServer.get("description"), is(nullValue()));
        assertThat(response.has("database-server"), is(false));
        assertThat(databaseServer.has("database_product"), is(true));
        assertThat(response.has("server_info"), is(true));
      } finally {
        client.closeGracefully();
      }
    }
  }

  @Test
  public void errorStateFailsEarly() {
    final McpServerInitializer initializer =
        new McpServerInitializer(
            null, null, McpServerTransportType.http, Collections.emptyList(), "", "");

    try (final ConfigurableApplicationContext app =
        new SpringApplicationBuilder(McpServer.class)
            .initializers(initializer)
            .profiles(McpServerTransportType.http.name())
            .properties("server.port=0")
            .run()) {

      final String port = app.getEnvironment().getProperty("local.server.port");
      final McpSyncClient client =
          McpClient.sync(
                  HttpClientStreamableHttpTransport.builder("http://localhost:" + port).build())
              .requestTimeout(Duration.ofSeconds(30))
              .build();
      try {
        final InitializeResult result = client.initialize();
        assertThat(result.instructions(), containsString("could not connect to the database"));

        // Tools are still listed
        final List<String> toolNames = client.listTools().tools().stream().map(Tool::name).toList();
        assertThat(toolNames, hasItems("list", "describe_tables", "mcp-server-health"));

        // Tool calls fail with a descriptive message
        for (final String toolName : List.of("list", "about_database")) {
          final CallToolResult failed =
              client.callTool(
                  CallToolRequest.builder(toolName).arguments(Collections.emptyMap()).build());
          assertThat(toolName, failed.isError(), is(true));
          assertThat(
              ((TextContent) failed.content().getFirst()).text(),
              containsString("in an error state"));
        }

        // Resource reads fail
        assertThrows(
            RuntimeException.class,
            () ->
                client.readResource(ReadResourceRequest.builder("catalog://tables/BOOKS").build()));

        // Health reports the error state
        final CallToolResult health =
            client.callTool(
                CallToolRequest.builder("mcp-server-health")
                    .arguments(Collections.emptyMap())
                    .build());
        assertThat(health.isError(), is(not(true)));
        assertThat(
            ((TextContent) health.content().getFirst()).text(),
            containsString("\"in-error-state\":true"));
      } finally {
        client.closeGracefully();
      }
    }
  }
}
