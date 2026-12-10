package schemacrawler.tools.ai.mcpserver;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.instanceOf;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.emptyString;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import java.util.Collections;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.MapPropertySource;
import schemacrawler.ermodel.model.ERModel;
import schemacrawler.importance.model.ImportanceModel;
import schemacrawler.schema.Catalog;
import schemacrawler.schemacrawler.exceptions.ExecutionRuntimeException;
import schemacrawler.test.utility.crawl.LightCatalogUtility;
import schemacrawler.tools.ai.mcpserver.server.DatabaseIdentity;
import schemacrawler.tools.ai.mcpserver.utility.DatabaseIdentityUtility;
import schemacrawler.vocabulary.Vocabulary;
import us.fatehi.test.utility.TestObjectUtility;
import us.fatehi.utility.datasource.DatabaseConnectionSource;
import us.fatehi.utility.datasource.DatabaseConnectionSources;

public class McpServerInitializerTest {

  private static final String INSTRUCTIONS_PROPERTY = "spring.ai.mcp.server.instructions";
  private static final String STARTUP_ERROR_MESSAGE =
      "The SchemaCrawler AI MCP Server could not connect to the database.";
  private static final String TOOLS_USAGE_GUIDE_HEADER =
      "Tools Usage Guide for SchemaCrawler AI MCP Server";

  private Catalog catalog;

  @BeforeEach
  public void setupCatalog() {
    catalog = LightCatalogUtility.lightCatalog();
  }

  @Test
  public void testDatabaseIdentityInErrorState() {
    // A mock connection source cannot connect, so the server is in an error state
    final DatabaseConnectionSource connectionSource = mock(DatabaseConnectionSource.class);
    final McpServerInitializer initializer =
        new McpServerInitializer(
            catalog,
            connectionSource,
            McpServerTransportType.stdio,
            Collections.emptyList(),
            "crm-prod",
            "CRM system of record");

    final DatabaseIdentity identity =
        getContext(initializer).getBean("databaseIdentity", DatabaseIdentity.class);

    assertThat(identity.alias().toString(), is("crm-prod"));
    assertThat(identity.description(), is("CRM system of record"));
    assertThat(identity.serverFingerprint().fingerprint(), is(""));
    assertThat(identity.databaseProduct().getName(), is(""));
  }

  @Test
  public void testDatabaseIdentityWithAliasAndDescription() {
    final McpServerInitializer initializer =
        new McpServerInitializer(
            catalog,
            connectionSource(),
            McpServerTransportType.stdio,
            Collections.emptyList(),
            "crm-prod",
            "CRM system of record");

    final DatabaseIdentity identity =
        getContext(initializer).getBean("databaseIdentity", DatabaseIdentity.class);

    final DatabaseIdentity expected =
        DatabaseIdentityUtility.from("crm-prod", "CRM system of record", catalog);
    assertThat(identity, is(expected));
  }

  @Test
  public void testDatabaseIdentityWithoutAlias() {
    final McpServerInitializer initializer =
        new McpServerInitializer(
            catalog,
            connectionSource(),
            McpServerTransportType.stdio,
            Collections.emptyList(),
            "",
            "");

    final DatabaseIdentity identity =
        getContext(initializer).getBean("databaseIdentity", DatabaseIdentity.class);

    assertThat(identity.alias().toString(), is(not(emptyString())));
    assertThat(identity.description(), is(""));
  }

  @Test
  public void testErrorInNonStdioTransport() {
    final McpServerInitializer initializer =
        new McpServerInitializer(
            catalog, null, McpServerTransportType.http, Collections.emptyList(), "", "");

    final ApplicationContext context = getContext(initializer);

    assertThat(context.getBean("isInErrorState", Boolean.class), is(true));
  }

  @Test
  public void testErrorInStdioTransport() {
    // In stdio, it should not throw but set isInErrorState to true
    final McpServerInitializer initializer =
        new McpServerInitializer(
            catalog, null, McpServerTransportType.stdio, Collections.emptyList(), "", "");

    final ApplicationContext context = getContext(initializer);

    assertThat(context.getBean("isInErrorState", Boolean.class), is(true));
  }

  @Test
  public void testErrorStateRegistersNoCatalogData() {
    final McpServerInitializer initializer =
        new McpServerInitializer(
            null,
            connectionSource(),
            McpServerTransportType.stdio,
            Collections.emptyList(),
            "",
            "");

    final ApplicationContext context = getContext(initializer);

    assertThat(context.getBean("isInErrorState", Boolean.class), is(true));
    assertThat(context.getBean("isOffline", Boolean.class), is(true));
    assertThat(context.containsBean("catalog"), is(false));
    assertThat(context.containsBean("erModel"), is(false));
    assertThat(context.containsBean("importanceModel"), is(false));
    assertThat(context.containsBean("databaseConnectionSource"), is(false));
    assertThat(context.containsBean("connectionSource"), is(false));
    assertThat(context.getBean("mcpTransport"), is(McpServerTransportType.stdio));
    assertThat(context.getBean("databaseIdentity"), instanceOf(DatabaseIdentity.class));
  }

  @Test
  public void testInstructionsCannotBeOverridden() {
    final DatabaseConnectionSource connectionSource = mock(DatabaseConnectionSource.class);
    final McpServerInitializer initializer =
        new McpServerInitializer(
            catalog,
            connectionSource,
            McpServerTransportType.stdio,
            Collections.emptyList(),
            "",
            "");

    final GenericApplicationContext context = new GenericApplicationContext();
    context
        .getEnvironment()
        .getPropertySources()
        .addFirst(
            new MapPropertySource(
                "override", Map.of(INSTRUCTIONS_PROPERTY, "Overridden instructions")));
    initializer.initialize(context);
    context.refresh();

    @Nullable
    final String instructions = context.getEnvironment().getProperty(INSTRUCTIONS_PROPERTY);
    assertThat(instructions, containsString(STARTUP_ERROR_MESSAGE));
  }

  @Test
  public void testInstructionsInErrorState() {
    final DatabaseConnectionSource connectionSource = mock(DatabaseConnectionSource.class);
    final McpServerInitializer initializer =
        new McpServerInitializer(
            catalog,
            connectionSource,
            McpServerTransportType.stdio,
            Collections.emptyList(),
            "",
            "");

    final ApplicationContext context = getContext(initializer);

    @Nullable
    final String instructions = context.getEnvironment().getProperty(INSTRUCTIONS_PROPERTY);
    assertThat(context.getBean("isInErrorState", Boolean.class), is(true));
    assertThat(instructions, containsString(STARTUP_ERROR_MESSAGE));
  }

  @Test
  public void testInstructionsWithDescription() {
    final McpServerInitializer initializer =
        new McpServerInitializer(
            catalog,
            connectionSource(),
            McpServerTransportType.stdio,
            Collections.emptyList(),
            "",
            "CRM system of record");

    final ApplicationContext context = getContext(initializer);

    @Nullable
    final String instructions = context.getEnvironment().getProperty(INSTRUCTIONS_PROPERTY);
    assertThat(context.getBean("isInErrorState", Boolean.class), is(false));
    assertThat(instructions, containsString("CRM system of record\n\n"));
    assertThat(instructions, containsString(TOOLS_USAGE_GUIDE_HEADER));
  }

  @Test
  public void testMcpServerInitializerRegistersCatalogData() {
    final McpServerInitializer initializer =
        new McpServerInitializer(
            catalog,
            connectionSource(),
            McpServerTransportType.stdio,
            Collections.emptyList(),
            "",
            "");

    final ApplicationContext context = getContext(initializer);

    assertThat(context.getBean("catalog"), is(catalog));
    assertThat(context.getBean("erModel"), instanceOf(ERModel.class));
    assertThat(
        context.getBean("databaseConnectionSource"), instanceOf(DatabaseConnectionSource.class));
    assertThat(context.getBean("importanceModel"), instanceOf(ImportanceModel.class));
    // The vocabulary is part of the importance model, and is not a separate bean
    assertThat(context.containsBean("vocabulary"), is(false));
    assertThat(
        context.getBean("importanceModel", ImportanceModel.class).getVocabulary(),
        instanceOf(Vocabulary.class));
    assertThat(context.getBean("mcpTransport"), is(McpServerTransportType.stdio));
    assertThat(context.getBean("isInErrorState", Boolean.class), is(false));
  }

  @Test
  public void testUnknownTransport() {
    final DatabaseConnectionSource connectionSource = mock(DatabaseConnectionSource.class);
    assertThrows(
        ExecutionRuntimeException.class,
        () ->
            new McpServerInitializer(
                catalog,
                connectionSource,
                McpServerTransportType.unknown,
                Collections.emptyList(),
                "",
                ""));
  }

  private DatabaseConnectionSource connectionSource() {
    return DatabaseConnectionSources.fromConnection(TestObjectUtility.mockConnection());
  }

  private ApplicationContext getContext(final McpServerInitializer initializer) {
    final GenericApplicationContext context = new GenericApplicationContext();
    initializer.initialize(context);
    context.refresh();
    return context;
  }
}
