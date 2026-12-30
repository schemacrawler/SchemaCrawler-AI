/*
 * SchemaCrawler AI
 * http://www.schemacrawler.com
 * Copyright (c) 2000-2027, Sualeh Fatehi <sualeh@hotmail.com>.
 * All rights reserved.
 * SPDX-License-Identifier: BUSL-1.1
 */

package schemacrawler.tools.ai.mcpserver;

import static java.util.Objects.requireNonNull;
import static us.fatehi.utility.Utility.isBlank;

import us.fatehi.utility.readconfig.EnvironmentVariableConfig;
import us.fatehi.utility.readconfig.ReadConfig;

/** Inner class that handles the MCP server setup. */
public final class McpServerContext {

  private static final String MCP_SERVER_TRANSPORT = "SCHCRWLR_MCP_SERVER_TRANSPORT";

  private final ReadConfig envMap;
  private final McpServerTransportType transport;

  /** Default constructor that uses System.getenv */
  public McpServerContext() {
    this((EnvironmentVariableConfig) System::getenv);
  }

  /**
   * Constructor with environment variable accessor for testing
   *
   * @param envMap The environment variable accessor
   */
  public McpServerContext(final ReadConfig envMap) {
    this.envMap = requireNonNull(envMap, "No environment accessor provided");
    transport = readTransport();
  }

  public McpServerTransportType mcpTransport() {
    return transport;
  }

  /**
   * Parses a string and returns a valid transport.
   *
   * @param value The transport string to check
   * @return McpServerTransportType Non-null value
   */
  McpServerTransportType readTransport() {
    final McpServerTransportType defaultValue = McpServerTransportType.stdio;

    final String value = envMap.getStringValue(MCP_SERVER_TRANSPORT, "");
    if (isBlank(value)) {
      return defaultValue;
    }
    try {
      McpServerTransportType transport = McpServerTransportType.valueOf(value);
      if (transport == McpServerTransportType.unknown) {
        transport = defaultValue;
      }
      return transport;
    } catch (final Exception e) {
      return defaultValue;
    }
  }
}
