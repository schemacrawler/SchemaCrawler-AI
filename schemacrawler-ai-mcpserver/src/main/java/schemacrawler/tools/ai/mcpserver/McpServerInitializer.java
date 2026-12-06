/*
 * SchemaCrawler AI
 * http://www.schemacrawler.com
 * Copyright (c) 2000-2027, Sualeh Fatehi <sualeh@hotmail.com>.
 * All rights reserved.
 * SPDX-License-Identifier: BUSL-1.1
 */

package schemacrawler.tools.ai.mcpserver;

import static java.util.Objects.requireNonNull;

import java.util.Collection;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.support.GenericApplicationContext;
import schemacrawler.ermodel.model.ERModel;
import schemacrawler.importance.model.ImportanceModel;
import schemacrawler.importance.model.implementation.ImportanceModelBuilder;
import schemacrawler.schema.Catalog;
import schemacrawler.schemacrawler.exceptions.ExecutionRuntimeException;
import schemacrawler.tools.ai.mcpserver.server.DatabaseIdentity;
import schemacrawler.tools.ai.mcpserver.utility.DatabaseConnectionSourceUtility;
import schemacrawler.tools.ai.mcpserver.utility.DatabaseIdentityUtility;
import schemacrawler.tools.ai.mcpserver.utility.InErrorFactory;
import schemacrawler.tools.ai.tools.FunctionDefinitionRegistry;
import schemacrawler.tools.state.AbstractExecutionState;
import schemacrawler.tools.utility.SchemaCrawlerUtility;
import schemacrawler.vocabulary.Vocabulary;
import us.fatehi.utility.datasource.DatabaseConnectionSource;
import us.fatehi.utility.string.StringFormat;

public class McpServerInitializer extends AbstractExecutionState
    implements ApplicationContextInitializer<GenericApplicationContext> {

  private static final Logger LOGGER = Logger.getLogger(McpServerInitializer.class.getName());

  private final boolean isInErrorState;
  private final McpServerTransportType mcpTransport;
  private final ExcludeTools excludeTools;
  private final DatabaseIdentity databaseIdentity;

  public McpServerInitializer(
      final Catalog catalog,
      final DatabaseConnectionSource connectionSource,
      final McpServerTransportType mcpTransport,
      final Collection<String> excludeTools) {

    this.mcpTransport = requireNonNull(mcpTransport, "No MCP Server transport provided");
    if (mcpTransport == McpServerTransportType.unknown) {
      throw new ExecutionRuntimeException("Unknown MCP Server transport type");
    }

    boolean isInErrorState = !DatabaseConnectionSourceUtility.canConnect(connectionSource);

    if (catalog == null) {
      isInErrorState = true;
    }

    if (isInErrorState) {
      setCatalog(InErrorFactory.createErroredCatalog());
      setERModel(InErrorFactory.createErroredERModel());
      setConnectionSource(InErrorFactory.createErroredConnectionSource());
    } else {
      setCatalog(catalog);
      setERModel(SchemaCrawlerUtility.buildERModel(catalog));
      setConnectionSource(connectionSource);
    }
    this.isInErrorState = isInErrorState;

    databaseIdentity = DatabaseIdentityUtility.from(null, null, nonErroredCatalog());

    if (excludeTools == null) {
      this.excludeTools = new ExcludeTools();
    } else {
      this.excludeTools = new ExcludeTools(excludeTools);
    }
  }

  public McpServerInitializer(
      final SchemaCrawlerContext scContext, final McpServerContext context) {
    requireNonNull(scContext, "No SchemaCrawler context provided");
    requireNonNull(context, "No MCP Server context provided");

    mcpTransport = context.mcpTransport();

    // Load the catalog with the catalog data source
    boolean isInErrorState = false;
    Catalog catalog;
    try {
      catalog = scContext.loadCatalog();
    } catch (final Exception e) {
      LOGGER.log(Level.WARNING, "Could not load catalog", e);
      if (mcpTransport != McpServerTransportType.stdio) {
        throw e;
      }
      catalog = InErrorFactory.createErroredCatalog();
      isInErrorState = true;
    }
    setCatalog(catalog);

    if (!isInErrorState) {
      setERModel(SchemaCrawlerUtility.buildERModel(catalog));
    } else {
      setERModel(InErrorFactory.createErroredERModel());
    }

    // Once the catalog is loaded, use the operations database connection source
    if (!isInErrorState) {
      DatabaseConnectionSource connectionSource;
      try {
        connectionSource = scContext.buildOperationsDatabaseConnectionSource();
        requireNonNull(connectionSource, "Connection source is not built");
      } catch (final Exception e) {
        if (mcpTransport != McpServerTransportType.stdio) {
          throw e;
        }
        connectionSource = InErrorFactory.createErroredConnectionSource();
      }
      setConnectionSource(connectionSource);
    } else {
      setConnectionSource(InErrorFactory.createErroredConnectionSource());
    }

    this.isInErrorState = isInErrorState;

    databaseIdentity =
        DatabaseIdentityUtility.from(
            scContext.databaseAlias(), scContext.databaseDescription(), nonErroredCatalog());

    excludeTools = new ExcludeTools(context.excludeTools());
  }

  @Override
  public void initialize(@NonNull final GenericApplicationContext context) {

    final Catalog catalog = getCatalog();
    final ERModel erModel = getERModel();
    final DatabaseConnectionSource connectionSource = getConnectionSource();
    final ImportanceModel importanceModel = isInErrorState ? null : buildImportanceModel(catalog);
    final Vocabulary vocabulary = isInErrorState ? null : importanceModel.getVocabulary();

    context.registerBean("mcpTransport", McpServerTransportType.class, () -> mcpTransport);
    context.registerBean(
        "databaseConnectionSource", DatabaseConnectionSource.class, () -> connectionSource);
    context.registerAlias("databaseConnectionSource", "connectionSource");
    context.registerBean("catalog", Catalog.class, () -> catalog);
    context.registerBean("erModel", ERModel.class, () -> erModel);
    if (importanceModel != null) {
      context.registerBean("importanceModel", ImportanceModel.class, () -> importanceModel);
    }
    context.registerBean("isInErrorState", Boolean.class, () -> isInErrorState);
    context.registerBean(
        "isOffline",
        Boolean.class,
        () -> DatabaseConnectionSourceUtility.isOffline(connectionSource));
    context.registerBean("databaseIdentity", DatabaseIdentity.class, () -> databaseIdentity);
    context.registerBean(
        "functionDefinitionRegistry",
        FunctionDefinitionRegistry.class,
        (@Nullable Supplier<FunctionDefinitionRegistry>)
            FunctionDefinitionRegistry::getFunctionDefinitionRegistry);
    context.registerBean("excludeTools", ExcludeTools.class, () -> excludeTools);

    // Highest precedence, so that the generated MCP server instructions cannot be overridden
    context
        .getEnvironment()
        .getPropertySources()
        .addFirst(new InstructionsPropertySource(isInErrorState, databaseIdentity, vocabulary));
  }

  /**
   * Builds the importance model once, from the baseline catalog. The model owns the schema
   * vocabulary, so the vocabulary is built with it. It can be overridden to supply a different
   * model, for example one with a fixed vocabulary in tests.
   *
   * @param catalog Loaded catalog
   * @return Importance model, whose vocabulary is not shown unless it is trusted
   */
  protected ImportanceModel buildImportanceModel(final Catalog catalog) {
    final long start = System.nanoTime();
    final ImportanceModel importanceModel = ImportanceModelBuilder.builder(catalog).build();
    LOGGER.log(
        Level.INFO,
        new StringFormat(
            "Built importance model and schema vocabulary in %d ms",
            (System.nanoTime() - start) / 1_000_000L));
    return importanceModel;
  }

  // The errored catalog throws on every call, so it cannot provide identity values
  private Catalog nonErroredCatalog() {
    return isInErrorState ? null : getCatalog();
  }
}
