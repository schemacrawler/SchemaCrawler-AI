/*
 * SchemaCrawler AI
 * http://www.schemacrawler.com
 * Copyright (c) 2000-2027, Sualeh Fatehi <sualeh@hotmail.com>.
 * All rights reserved.
 * SPDX-License-Identifier: BUSL-1.1
 */

package schemacrawler.tools.command.mcpserver;

import org.jspecify.annotations.NonNull;
import schemacrawler.tools.ai.mcpserver.McpServerTransportType;
import schemacrawler.tools.command.CommandOptions;

public record McpServerCommandOptions(@NonNull McpServerTransportType mcpTransport)
    implements CommandOptions {

  public McpServerCommandOptions {
    if (mcpTransport == null || mcpTransport == McpServerTransportType.unknown) {
      throw new IllegalArgumentException("No MCP Server transport specified");
    }
  }
}
