/*
 * SchemaCrawler AI
 * http://www.schemacrawler.com
 * Copyright (c) 2000-2027, Sualeh Fatehi <sualeh@hotmail.com>.
 * All rights reserved.
 * SPDX-License-Identifier: BUSL-1.1
 */

package schemacrawler.tools.ai.mcpserver.server.test;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.mock;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.util.ReflectionTestUtils;
import schemacrawler.ermodel.model.ERModel;
import schemacrawler.importance.model.ImportanceModel;
import schemacrawler.schema.Catalog;
import schemacrawler.test.utility.crawl.LightCatalogUtility;
import schemacrawler.tools.ai.mcpserver.ExcludeTools;
import schemacrawler.tools.ai.mcpserver.McpServerTransportType;
import schemacrawler.tools.ai.mcpserver.server.ServerHealth;
import schemacrawler.tools.ai.mcpserver.server.ToolHelper;
import schemacrawler.tools.ai.mcpserver.server.ToolProvider;
import schemacrawler.tools.ai.tools.FunctionDefinitionRegistry;
import us.fatehi.utility.datasource.DatabaseConnectionSource;

@TestInstance(Lifecycle.PER_CLASS)
@SpringJUnitConfig(classes = {ToolProvider.class, ToolProviderTest.MockConfig.class})
public class ToolProviderTest {

  @TestConfiguration
  static class MockConfig {
    @Bean
    Catalog catalog() {
      return LightCatalogUtility.lightCatalog();
    }

    @Bean
    DatabaseConnectionSource databaseConnectionSource() {
      return mock(DatabaseConnectionSource.class);
    }

    @Bean
    ERModel erModel() {
      return mock(ERModel.class);
    }

    @Bean
    ExcludeTools excludeTools() {
      return new ExcludeTools(Set.of("server-information"));
    }

    @Bean
    FunctionDefinitionRegistry functionDefinitionRegistry() {
      return FunctionDefinitionRegistry.getFunctionDefinitionRegistry();
    }

    @Bean
    ImportanceModel importanceModel() {
      return mock(ImportanceModel.class);
    }

    @Bean
    boolean isInErrorState() {
      return false;
    }

    @Bean
    boolean isOffline() {
      return false;
    }

    @Bean
    McpServerTransportType mcpTransport() {
      return McpServerTransportType.http;
    }

    @Bean
    ServerHealth serverHealth() {
      return mock(ServerHealth.class);
    }

    @Bean
    ToolHelper toolHelper() {
      final ToolHelper toolHelper = new ToolHelper();
      return toolHelper;
    }
  }

  private static final int NUM_TOOLS = 12;

  @Autowired private ToolProvider toolProvider;

  @Test
  @DisplayName("ToolProvider should return the right tools")
  public void testToolProvider() throws Exception {
    final List<SyncToolSpecification> schemaCrawlerTools = toolProvider.schemaCrawlerTools();
    assertThat(schemaCrawlerTools.size(), is(NUM_TOOLS));

    final List<String> actualToolNames =
        schemaCrawlerTools.stream().map(function -> function.tool().name()).toList();
    assertThat(
        actualToolNames,
        containsInAnyOrder(
            "about_database",
            "describe_er_relationships",
            "describe_routines",
            "describe_tables",
            "diagram",
            "detect_clusters",
            "lint",
            "list",
            "list_members_of_tables",
            "table_sample",
            "table_importance",
            "table_path"));
  }

  @Test
  @DisplayName("Without a database, only table sample is not provided")
  public void testToolProviderOffline() {
    ReflectionTestUtils.setField(toolProvider, "isOffline", true);
    try {
      final List<String> actualToolNames =
          toolProvider.schemaCrawlerTools().stream()
              .map(function -> function.tool().name())
              .toList();
      assertThat(actualToolNames, hasItems("lint", "diagram"));
      assertThat(actualToolNames, not(hasItem("table_sample")));
      assertThat(actualToolNames.size(), is(NUM_TOOLS - 1));
    } finally {
      ReflectionTestUtils.setField(toolProvider, "isOffline", false);
    }
  }
}
