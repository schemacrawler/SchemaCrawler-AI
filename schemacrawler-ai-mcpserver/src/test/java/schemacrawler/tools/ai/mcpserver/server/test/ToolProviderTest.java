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
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.McpSyncServerExchange;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.util.ReflectionTestUtils;
import schemacrawler.ermodel.model.ERModel;
import schemacrawler.importance.model.ImportanceModel;
import schemacrawler.importance.model.implementation.ImportanceModelBuilder;
import schemacrawler.schema.Catalog;
import schemacrawler.schemacrawler.exceptions.ExecutionRuntimeException;
import schemacrawler.test.utility.crawl.LightCatalogUtility;
import schemacrawler.tools.ai.mcpserver.ExcludeTools;
import schemacrawler.tools.ai.mcpserver.McpServerTransportType;
import schemacrawler.tools.ai.mcpserver.server.DatabaseIdentity;
import schemacrawler.tools.ai.mcpserver.server.ErrorStateCheck;
import schemacrawler.tools.ai.mcpserver.server.ServerHealth;
import schemacrawler.tools.ai.mcpserver.server.ToolHelper;
import schemacrawler.tools.ai.mcpserver.server.ToolProvider;
import schemacrawler.tools.ai.mcpserver.test.TestVocabularies;
import schemacrawler.tools.ai.mcpserver.utility.DatabaseIdentityUtility;
import schemacrawler.tools.ai.mcpserver.utility.VocabularyTerms;
import schemacrawler.tools.ai.tools.FunctionDefinitionRegistry;
import schemacrawler.vocabulary.Vocabulary;
import schemacrawler.vocabulary.VocabularyTerm;
import tools.jackson.databind.JsonNode;
import us.fatehi.utility.datasource.DatabaseConnectionSource;
import us.fatehi.utility.jdbc.serverfingerprint.DatabaseServerFingerprint;
import us.fatehi.utility.jdbc.serverfingerprint.FingerprintConfidence;
import us.fatehi.utility.jdbc.serverfingerprint.HostClassification;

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
    DatabaseIdentity databaseIdentity(final Catalog catalog) {
      final DatabaseIdentity fromCatalog =
          DatabaseIdentityUtility.from("crm-prod", "CRM system of record", catalog);
      return new DatabaseIdentity(
          fromCatalog.alias(),
          fromCatalog.description(),
          fromCatalog.databaseProduct(),
          new DatabaseServerFingerprint(
              "testdb",
              HostClassification.INTERNAL,
              "test-fingerprint",
              FingerprintConfidence.HIGH));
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

  private static final int NUM_TOOLS = 11;

  private static ImportanceModel model(final Vocabulary vocabulary) {
    return ImportanceModelBuilder.builder(LightCatalogUtility.lightCatalog())
        .withVocabulary(vocabulary)
        .build();
  }

  @Autowired private ToolProvider toolProvider;

  @Autowired private DatabaseIdentity databaseIdentity;

  @Autowired private ServerHealth serverHealth;

  @Test
  @DisplayName("about_database is provided by the MCP server with configured identity")
  public void testAboutDatabase() {
    final JsonNode result = toolProvider.aboutDatabase(null);
    final JsonNode databaseServer = result.get("database_server");

    assertThat(databaseServer.get("alias").asString(), is("crm-prod"));
    assertThat(databaseServer.get("description").asString(), is("CRM system of record"));
    assertThat(databaseServer.get("database_product").get("name").asString(), is("Test Database"));
    assertThat(
        databaseServer.get("database_product").get("version").asString().isBlank(), is(false));
    assertThat(
        databaseServer.get("database_server_fingerprint").get("fingerprint").asString(),
        is("test-fingerprint"));
    assertThat(
        databaseServer.get("database_server_fingerprint").get("confidence").asString(),
        is(FingerprintConfidence.HIGH.name()));
    assertThat(
        databaseServer
            .get("database_server_fingerprint")
            .get("database_system_identifier")
            .asString(),
        is("testdb"));
    assertThat(result.get("server_info").isArray(), is(true));
  }

  @Test
  @DisplayName("about_database description says to start there and mentions the terms")
  public void testAboutDatabaseDescription() throws Exception {
    final String description =
        ToolProvider.class
            .getMethod("aboutDatabase", McpSyncServerExchange.class)
            .getAnnotation(McpTool.class)
            .description();
    assertThat(description, containsString("Start here"));
    assertThat(description, containsString("most used terms in object names"));
  }

  @Test
  @DisplayName("about_database omits medium-confidence fingerprints")
  public void testAboutDatabaseOmitsMediumConfidenceFingerprint() {
    final DatabaseIdentity originalIdentity = databaseIdentity;
    final DatabaseIdentity mediumIdentity =
        new DatabaseIdentity(
            "crm-prod",
            "CRM system of record",
            databaseIdentity.databaseProduct(),
            new DatabaseServerFingerprint(
                "testdb",
                HostClassification.INTERNAL,
                "test-fingerprint",
                FingerprintConfidence.MEDIUM));
    ReflectionTestUtils.setField(toolProvider, "databaseIdentity", mediumIdentity);
    try {
      final JsonNode databaseServer = toolProvider.aboutDatabase(null).get("database_server");
      assertThat(databaseServer.has("database_server_fingerprint"), is(false));
    } finally {
      ReflectionTestUtils.setField(toolProvider, "databaseIdentity", originalIdentity);
    }
  }

  @Test
  @DisplayName("about_database has terms only when the vocabulary is trusted")
  public void testAboutDatabaseTerms() {
    final JsonNode withoutVocabulary = toolProvider.aboutDatabase(null);
    assertThat(withoutVocabulary.has("terms"), is(false));
    assertThat(withoutVocabulary.has("terms_usage"), is(false));

    final Object originalModel = ReflectionTestUtils.getField(toolProvider, "importanceModel");
    final Vocabulary untrustedVocabulary = TestVocabularies.untrusted();
    ReflectionTestUtils.setField(toolProvider, "importanceModel", model(untrustedVocabulary));
    try {
      final JsonNode untrusted = toolProvider.aboutDatabase(null);
      assertThat(untrusted.toString(), is(withoutVocabulary.toString()));

      final Vocabulary trustedVocabulary = TestVocabularies.trusted(12);
      ReflectionTestUtils.setField(toolProvider, "importanceModel", model(trustedVocabulary));
      final JsonNode trusted = toolProvider.aboutDatabase(null);
      final VocabularyTerm firstTerm = trustedVocabulary.terms().get(0);
      assertThat(trusted.get("terms").size(), is(trustedVocabulary.terms().size()));
      assertThat(trusted.get("terms").get(0).get("word").asString(), is(firstTerm.word()));
      assertThat(trusted.get("terms").get(0).get("count").asInt(), is(firstTerm.objectCount()));
      assertThat(trusted.get("terms_usage").asString(), is(VocabularyTerms.USAGE_SENTENCE));
      // Existing contents are unchanged
      assertThat(trusted.get("database_server"), is(withoutVocabulary.get("database_server")));
      assertThat(trusted.get("server_info"), is(withoutVocabulary.get("server_info")));
    } finally {
      ReflectionTestUtils.setField(toolProvider, "importanceModel", originalModel);
    }
  }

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
  @DisplayName("Without a database, lint and diagram are provided, but table sample is not")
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

  @Test
  @DisplayName("about_database fails with a descriptive message in the error state")
  public void testAboutDatabaseInErrorState() {
    when(serverHealth.isInErrorState()).thenReturn(true);
    try {
      final ExecutionRuntimeException e =
          assertThrows(ExecutionRuntimeException.class, () -> toolProvider.aboutDatabase(null));
      assertThat(e.getMessage(), is(ErrorStateCheck.ERROR_MESSAGE));
    } finally {
      when(serverHealth.isInErrorState()).thenReturn(false);
    }
  }
}
