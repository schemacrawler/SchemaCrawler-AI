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
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import schemacrawler.tools.options.Config;
import schemacrawler.tools.options.ConfigUtility;
import us.fatehi.test.utility.extensions.WithSystemProperty;

@DisplayName("MCP Server configuration tests")
public class McpServerContextTest {

  private Config envAccessor;

  private McpServerContext context;

  @Test
  @WithSystemProperty(key = "SCHCRWLR_MCP_SERVER_TRANSPORT", value = "http")
  void defaultAccessorDoesNotReadSystemProperties() {
    assumeTrue(System.getenv("SCHCRWLR_MCP_SERVER_TRANSPORT") == null);
    assertThat(new McpServerContext().mcpTransport(), is(McpServerTransportType.stdio));
  }

  @BeforeEach
  void setUp() {
    envAccessor = ConfigUtility.newConfig();
  }

  @Test
  @DisplayName("Should validate transport correctly")
  void shouldValidateTransport() {
    // Test stdio transport
    envAccessor.put("SCHCRWLR_MCP_SERVER_TRANSPORT", "stdio");
    context = new McpServerContext(envAccessor);
    assertThat(context.mcpTransport(), is(McpServerTransportType.stdio));

    // Test http transport
    envAccessor.put("SCHCRWLR_MCP_SERVER_TRANSPORT", "http");
    context = new McpServerContext(envAccessor);
    assertThat(context.mcpTransport(), is(McpServerTransportType.http));

    // Test unknown value defaults to stdio
    envAccessor.put("SCHCRWLR_MCP_SERVER_TRANSPORT", "unknown");
    context = new McpServerContext(envAccessor);
    assertThat(context.mcpTransport(), is(McpServerTransportType.stdio));

    // Test null defaults to stdio
    envAccessor.put("SCHCRWLR_MCP_SERVER_TRANSPORT", null);
    context = new McpServerContext(envAccessor);
    assertThat(context.mcpTransport(), is(McpServerTransportType.stdio));

    // Test empty string defaults to stdio
    envAccessor.put("SCHCRWLR_MCP_SERVER_TRANSPORT", "");
    context = new McpServerContext(envAccessor);
    assertThat(context.mcpTransport(), is(McpServerTransportType.stdio));
  }
}
