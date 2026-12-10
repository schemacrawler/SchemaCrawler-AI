package schemacrawler.tools.ai.mcpserver;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.spy;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import schemacrawler.schema.Catalog;
import schemacrawler.tools.ai.mcpserver.utility.DatabaseConnectionSourceUtility;
import schemacrawler.tools.options.Config;
import schemacrawler.tools.options.ConfigUtility;
import us.fatehi.utility.datasource.DatabaseConnectionSource;

@DisplayName("MCP server start-up from the environment")
public class McpServerMainTest {

  private Config env;

  @BeforeEach
  void setUp() {
    env = ConfigUtility.newConfig();
    System.setProperty("server.port", "0");
  }

  @AfterEach
  void tearDown() {
    System.clearProperty("server.port");
  }

  @Test
  @DisplayName("Catalog load failure with stdio gives no catalog, for the error state")
  void loadFailureWithStdio() {
    env.put("SCHCRWLR_SERVER", "offline"); // No snapshot, so loading fails
    final SchemaCrawlerContext scContext = new SchemaCrawlerContext(env);

    final Catalog catalog = McpServerMain.loadCatalog(scContext, McpServerTransportType.stdio);

    assertThat(catalog, is(nullValue()));
  }

  @Test
  @DisplayName("Catalog load failure with HTTP fails")
  void loadFailureWithHttp() {
    env.put("SCHCRWLR_SERVER", "offline"); // No snapshot, so loading fails
    final SchemaCrawlerContext scContext = new SchemaCrawlerContext(env);

    assertThrows(
        RuntimeException.class,
        () -> McpServerMain.loadCatalog(scContext, McpServerTransportType.http));
  }

  @Test
  @DisplayName("Offline server without a snapshot path fails start-up with HTTP")
  void offlineWithoutSnapshotFailsStartUpWithHttp() {
    env.put("SCHCRWLR_SERVER", "offline");
    env.put("SCHCRWLR_MCP_SERVER_TRANSPORT", "http");

    assertThrows(
        RuntimeException.class,
        () ->
            McpServerMain.startMcpServer(new SchemaCrawlerContext(env), new McpServerContext(env)));
  }

  @Test
  @DisplayName("Source is closed after start-up fails")
  void sourceClosedAfterFailedStartUp() {
    env.put("SCHCRWLR_JDBC_URL", "jdbc:hsqldb:mem:failed_startup");
    env.put("SCHCRWLR_MCP_SERVER_TRANSPORT", "http");
    final SchemaCrawlerContext scContext = spy(new SchemaCrawlerContext(env));
    final AtomicReference<DatabaseConnectionSource> source = new AtomicReference<>();
    doAnswer(
            invocation -> {
              source.set(scContext.buildConnectionSource());
              throw new IllegalStateException("Load failed after the source was built");
            })
        .when(scContext)
        .loadCatalog();

    assertThrows(
        IllegalStateException.class,
        () -> McpServerMain.startMcpServer(scContext, new McpServerContext(env)));

    assertThat(source.get(), is(notNullValue()));
    assertThat(DatabaseConnectionSourceUtility.canConnect(source.get()), is(false));
  }

  @Test
  @DisplayName("Source is closed after the server stops")
  void sourceClosedAfterShutdown() {
    env.put("SCHCRWLR_JDBC_URL", "jdbc:hsqldb:mem:server_stops");
    env.put("SCHCRWLR_MCP_SERVER_TRANSPORT", "http");
    final SchemaCrawlerContext scContext = new SchemaCrawlerContext(env);
    final DatabaseConnectionSource source = scContext.buildConnectionSource();

    final ConfigurableApplicationContext app =
        McpServerMain.startMcpServer(scContext, new McpServerContext(env));
    assertThat(DatabaseConnectionSourceUtility.canConnect(source), is(true));

    app.close();

    assertThat(DatabaseConnectionSourceUtility.canConnect(source), is(false));
  }
}
