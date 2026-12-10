/*
 * SchemaCrawler AI
 * http://www.schemacrawler.com
 * Copyright (c) 2000-2027, Sualeh Fatehi <sualeh@hotmail.com>.
 * All rights reserved.
 * SPDX-License-Identifier: BUSL-1.1
 */

package schemacrawler.tools.ai.mcpserver.server;

import static java.util.Objects.requireNonNull;

import schemacrawler.schemacrawler.exceptions.ExecutionRuntimeException;
import us.fatehi.utility.UtilityMarker;

/** Fails requests that need catalog data when the server is in the error state. */
@UtilityMarker
public final class ErrorStateCheck {

  public static final String ERROR_MESSAGE =
      """
      The SchemaCrawler AI MCP server is in an error state.
      Database schema metadata is not available,
      since it could not make a connection to the database.
      Check the server error logs, correct the error, and
      restart the server.
      """
          .strip()
          .trim();

  /**
   * Throws an exception with a descriptive message if the server is in the error state.
   *
   * @param serverHealth Server health
   * @throws ExecutionRuntimeException If the server is in the error state
   */
  public static void failIfInErrorState(final ServerHealth serverHealth) {
    requireNonNull(serverHealth, "No server health provided");
    if (serverHealth.isInErrorState()) {
      throw new ExecutionRuntimeException(ERROR_MESSAGE);
    }
  }

  private ErrorStateCheck() {
    // Prevent instantiation
  }
}
