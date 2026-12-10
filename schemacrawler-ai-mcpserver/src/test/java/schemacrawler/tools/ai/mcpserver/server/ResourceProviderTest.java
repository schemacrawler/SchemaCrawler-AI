package schemacrawler.tools.ai.mcpserver.server;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import io.modelcontextprotocol.util.DefaultMcpUriTemplateManager;
import io.modelcontextprotocol.util.McpUriTemplateManager;
import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.ai.mcp.annotation.McpResource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.util.ReflectionTestUtils;
import schemacrawler.ermodel.model.ERModel;
import schemacrawler.importance.model.ImportanceModel;
import schemacrawler.importance.model.implementation.ImportanceModelBuilder;
import schemacrawler.schema.Catalog;
import schemacrawler.schema.Routine;
import schemacrawler.schema.Table;
import schemacrawler.schemacrawler.SchemaReference;
import schemacrawler.schemacrawler.exceptions.ExecutionRuntimeException;
import schemacrawler.test.utility.crawl.LightCatalogUtility;
import schemacrawler.test.utility.crawl.LightProcedure;
import schemacrawler.test.utility.crawl.LightTable;
import schemacrawler.tools.ai.mcpserver.ExcludeTools;
import schemacrawler.tools.ai.mcpserver.McpServerTransportType;
import schemacrawler.tools.ai.mcpserver.test.TestVocabularies;
import schemacrawler.utility.identity.ObjectIds;
import schemacrawler.vocabulary.Vocabulary;
import schemacrawler.vocabulary.VocabularyTerm;
import us.fatehi.test.utility.TestObjectUtility;
import us.fatehi.utility.datasource.DatabaseConnectionSource;
import us.fatehi.utility.datasource.DatabaseConnectionSources;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = {ResourceProviderTest.MockConfig.class, ResourceProvider.class})
public class ResourceProviderTest {

  @TestConfiguration
  static class MockConfig {
    @Bean
    Catalog catalog() {
      return spy(LightCatalogUtility.lightCatalog());
    }

    @Bean
    DatabaseConnectionSource databaseConnectionSource() {
      return DatabaseConnectionSources.fromConnection(TestObjectUtility.mockConnection());
    }

    @Bean
    ERModel erModel() {
      return TestObjectUtility.makeTestObject(ERModel.class);
    }

    @Bean
    ExcludeTools excludeTools() {
      return new ExcludeTools();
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
      final ServerHealth serverHealth = mock(ServerHealth.class);
      return serverHealth;
    }
  }

  private static SchemaReference schema = new SchemaReference("PUBLIC", "BOOKS");

  @Autowired private ResourceProvider resourceProvider;

  @Autowired private Catalog catalog;

  @Autowired private ServerHealth serverHealth;

  private final Table table1 = new LightTable(schema, "BOOKS");
  private final Table table2 = new LightTable(new SchemaReference("PUBLIC", "OTHER"), "BOOKS");

  @Test
  public void testAmbiguousMatch() {
    when(catalog.getTables()).thenReturn(List.of(table1, table2));

    final ExecutionRuntimeException e =
        assertThrows(
            ExecutionRuntimeException.class, () -> resourceProvider.getTableDetails("BOOKS"));
    assertThat(e.getMessage(), is("<BOOKS> has too many matches - provide a fully-qualified name"));
  }

  @Test
  public void testGetRoutineDetails() {
    final Routine routine = new LightProcedure(schema, "NEW_BOOK");
    when(catalog.getRoutines()).thenReturn(List.of(routine));

    final String details = resourceProvider.getRoutineDetails("PUBLIC.BOOKS.NEW_BOOK");
    assertThat(details, is(containsString("NEW_BOOK")));
  }

  @Test
  public void testGetRoutineDetailsNotFound() {
    when(catalog.getRoutines()).thenReturn(Collections.emptyList());
    final ExecutionRuntimeException e =
        assertThrows(
            ExecutionRuntimeException.class,
            () -> resourceProvider.getRoutineDetails("NON_EXISTENT"));
    assertThat(e.getMessage(), is("<NON_EXISTENT> not found"));
  }

  @Test
  public void testGetTableDetails() {
    when(catalog.getTables()).thenReturn(List.of(table1));

    final String details = resourceProvider.getTableDetails("PUBLIC.BOOKS.BOOKS");
    assertThat(details, is(containsString("BOOKS")));
  }

  @Test
  public void testGetTableDetailsNotFound() {
    when(catalog.getTables()).thenReturn(Collections.emptyList());
    final ExecutionRuntimeException e =
        assertThrows(
            ExecutionRuntimeException.class,
            () -> resourceProvider.getTableDetails("NON_EXISTENT"));
    assertThat(e.getMessage(), is("<NON_EXISTENT> not found"));
  }

  @Test
  public void testGetTableDetailsWithoutTermsWhenThereIsNoImportanceModel() {
    // As in the error state, where no importance model exists
    when(catalog.getTables()).thenReturn(List.of(table1));

    final String details = resourceProvider.getTableDetails("PUBLIC.BOOKS.BOOKS");

    assertThat(details, not(containsString("\"terms\"")));
  }

  @Test
  public void testGetTableDetailsWithoutTermsWhenVocabularyIsNotTrusted() {
    when(catalog.getTables()).thenReturn(List.of(table1));
    final Vocabulary vocabulary = TestVocabularies.untrustedWithTable(schema, "BOOKS");
    // The vocabulary has terms for the table, but they are not shown
    assertThat(vocabulary.termsOf(table1.key()).size() > 0, is(true));

    final String details = getTableDetailsWithVocabulary(vocabulary);

    assertThat(details, is(containsString("BOOKS")));
    assertThat(details, not(containsString("\"terms\"")));
  }

  @Test
  public void testGetTableDetailsWithRegexMetacharacterName() {
    final Table matchingTable = new LightTable(schema, "BOOKS.2026");
    final Table wildcardTable = new LightTable(schema, "BOOKSx2026");
    when(catalog.getTables()).thenReturn(List.of(matchingTable, wildcardTable));

    final String details = resourceProvider.getTableDetails("BOOKS.2026");
    assertThat(details, is(containsString("BOOKS.2026")));
  }

  @Test
  public void testGetTableDetailsWithTermsWhenVocabularyIsTrusted() {
    when(catalog.getTables()).thenReturn(List.of(table1));
    final Vocabulary vocabulary = TestVocabularies.trustedWithTable(schema, "BOOKS");
    final List<VocabularyTerm> terms = vocabulary.termsOf(table1.key());
    assertThat(terms.size() > 0, is(true));

    final String details = getTableDetailsWithVocabulary(vocabulary);

    assertThat(details, is(containsString("\"terms\"")));
    // The terms are in the same order as the vocabulary, and are limited
    final Matcher matcher = Pattern.compile("\"word\" : \"([a-z]+)\"").matcher(details);
    for (final VocabularyTerm term : terms.subList(0, Math.min(10, terms.size()))) {
      assertThat(matcher.find(), is(true));
      assertThat(matcher.group(1), is(term.word()));
    }
    assertThat(matcher.find(), is(false));
  }

  private String getTableDetailsWithVocabulary(final Vocabulary vocabulary) {
    final ImportanceModel importanceModel =
        ImportanceModelBuilder.builder(LightCatalogUtility.lightCatalog())
            .withVocabulary(vocabulary)
            .build();
    ReflectionTestUtils.setField(resourceProvider, "importanceModel", importanceModel);
    try {
      return resourceProvider.getTableDetails("PUBLIC.BOOKS.BOOKS");
    } finally {
      ReflectionTestUtils.setField(resourceProvider, "importanceModel", null);
    }
  }

  @Test
  public void testResourcesFailInErrorState() {
    when(serverHealth.isInErrorState()).thenReturn(true);
    try {
      final ExecutionRuntimeException tableException =
          assertThrows(
              ExecutionRuntimeException.class, () -> resourceProvider.getTableDetails("BOOKS"));
      assertThat(tableException.getMessage(), is(ErrorStateCheck.ERROR_MESSAGE));

      final ExecutionRuntimeException routineException =
          assertThrows(
              ExecutionRuntimeException.class,
              () -> resourceProvider.getRoutineDetails("NEW_BOOK"));
      assertThat(routineException.getMessage(), is(ErrorStateCheck.ERROR_MESSAGE));
    } finally {
      when(serverHealth.isInErrorState()).thenReturn(false);
    }
  }

  @Test
  public void testTableUriFromIdentifierReadsTheTable() throws Exception {
    final String template =
        ResourceProvider.class
            .getMethod("getTableDetails", String.class)
            .getAnnotation(McpResource.class)
            .uri();
    final McpUriTemplateManager templateManager = new DefaultMcpUriTemplateManager(template);

    for (final String name : List.of("BOOKS", "order details", "a/b", "注文")) {
      final Table table = new LightTable(schema, name);
      when(catalog.getTables()).thenReturn(List.of(table));

      final URI uri = ObjectIds.of(table).get().toUri();
      for (final String requestUri : List.of(uri.toString(), uri.toASCIIString())) {
        assertThat("<" + requestUri + "> matches", templateManager.matches(requestUri), is(true));
        final String tableName =
            templateManager.extractVariableValues(requestUri).get("table_name");
        final String details = resourceProvider.getTableDetails(tableName);
        assertThat("<" + requestUri + "> reads <" + name + ">", details, is(containsString(name)));
      }
    }
  }

  @Test
  public void testRoutineUriFromIdentifierReadsTheRoutine() throws Exception {
    final String template =
        ResourceProvider.class
            .getMethod("getRoutineDetails", String.class)
            .getAnnotation(McpResource.class)
            .uri();
    final McpUriTemplateManager templateManager = new DefaultMcpUriTemplateManager(template);

    for (final String name : List.of("NEW_BOOK", "find order", "a/b")) {
      final Routine routine = new LightProcedure(schema, name);
      when(catalog.getRoutines()).thenReturn(List.of(routine));

      final URI uri = ObjectIds.of(routine).get().toUri();
      assertThat("<" + uri + "> matches", templateManager.matches(uri.toString()), is(true));
      final String routineName =
          templateManager.extractVariableValues(uri.toString()).get("routine_name");
      final String details = resourceProvider.getRoutineDetails(routineName);
      assertThat("<" + uri + "> reads <" + name + ">", details, is(containsString(name)));
    }
  }

  @Test
  public void testNameWithPercentSignStillMatchesLiterally() {
    for (final String name : List.of("100%", "a%41")) {
      when(catalog.getTables()).thenReturn(List.of(new LightTable(schema, name)));
      final String details = resourceProvider.getTableDetails("PUBLIC.BOOKS." + name);
      assertThat(details, is(containsString(name)));
    }
  }
}
