/*
 * SchemaCrawler AI
 * http://www.schemacrawler.com
 * Copyright (c) 2000-2027, Sualeh Fatehi <sualeh@hotmail.com>.
 * All rights reserved.
 * SPDX-License-Identifier: BUSL-1.1
 */

package schemacrawler.tools.ai.mcpserver;

import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.ContextClosedEvent;
import schemacrawler.schema.Catalog;
import schemacrawler.tools.ai.mcpserver.utility.LoggingUtility;
import us.fatehi.utility.datasource.DatabaseConnectionSource;

/**
 * Construct SchemaCrawler arguments from environment variables and run SchemaCrawler AI MCP Server.
 */
public class McpServerMain {

  @SpringBootApplication
  public static class McpServer {}

  private static final Logger LOGGER = Logger.getLogger(McpServerMain.class.getName());

  /**
   * Main method that reads environment variables, constructs arguments, and runs SchemaCrawler AI
   * MCP Server.
   *
   * @param args Command line arguments (will be combined with environment variable arguments)
   * @throws Exception If an error occurs during execution
   */
  public static void main(final String[] args) throws Exception {
    McpServerMain.startMcpServer();
  }

  public static void startMcpServer() {

    LoggingInitializer.initialize();

    startMcpServer(new SchemaCrawlerContext(), new McpServerContext());
  }

  /**
   * Starts the MCP server with a catalog and a connection source from the caller, who keeps
   * ownership of the connection source, and so the server does not close it.
   */
  public static void startMcpServer(
      final Catalog catalog,
      final DatabaseConnectionSource databaseConnectionSource,
      final McpServerTransportType mcpTransport,
      final Collection<String> excludeTools) {

    LoggingInitializer.initialize();

    final ConfigurableApplicationContext app =
        new SpringApplicationBuilder(McpServer.class)
            .initializers(
                new McpServerInitializer(
                    catalog, databaseConnectionSource, mcpTransport, excludeTools, "", ""))
            .profiles(mcpTransport.name())
            .run();

    LoggingUtility.logStartup(app);
    LoggingUtility.logStartup(mcpTransport);
  }

  /**
   * Loads the catalog. If loading fails, the failure is rethrown unless the transport is stdio, in
   * which case null is returned, and the server will be in the error state.
   */
  static Catalog loadCatalog(
      final SchemaCrawlerContext scContext, final McpServerTransportType mcpTransport) {
    try {
      return scContext.loadCatalog();
    } catch (final RuntimeException e) {
      LOGGER.log(Level.WARNING, "Could not load catalog", e);
      if (mcpTransport != McpServerTransportType.stdio) {
        throw e;
      }
      return null;
    }
  }

  /**
   * Starts the MCP server from the environment configuration. The connection source that is built
   * is owned by this server, and is closed when the server stops or fails to start. If the catalog
   * cannot be loaded, the server starts in the error state with the stdio transport, and fails to
   * start with any other transport.
   *
   * @param scContext SchemaCrawler configuration
   * @param context MCP server configuration
   * @return Running application context
   */
  static ConfigurableApplicationContext startMcpServer(
      final SchemaCrawlerContext scContext, final McpServerContext context) {

    final McpServerTransportType mcpTransport = context.mcpTransport();
    try {
      final Catalog catalog = loadCatalog(scContext, mcpTransport);
      // No connection source is used in the error state, so it is not kept
      final DatabaseConnectionSource connectionSource =
          catalog == null ? null : scContext.buildConnectionSource();
      if (catalog == null) {
        scContext.close();
      }
      final McpServerInitializer initializer =
          new McpServerInitializer(
              catalog,
              connectionSource,
              mcpTransport,
              context.excludeTools(),
              scContext.databaseAlias(),
              scContext.databaseDescription());

      final ConfigurableApplicationContext app =
          new SpringApplicationBuilder(McpServer.class)
              .initializers(initializer)
              .listeners((ApplicationListener<ContextClosedEvent>) event -> scContext.close())
              .profiles(mcpTransport.name())
              .run();

      LoggingUtility.logStartup(app);
      LoggingUtility.logStartup(mcpTransport);
      return app;
    } catch (final RuntimeException e) {
      scContext.close();
      throw e;
    }
  }
}
