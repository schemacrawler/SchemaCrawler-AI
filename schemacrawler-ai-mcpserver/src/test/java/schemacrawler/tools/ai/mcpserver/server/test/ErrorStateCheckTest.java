/*
 * SchemaCrawler AI
 * http://www.schemacrawler.com
 * Copyright (c) 2000-2027, Sualeh Fatehi <sualeh@hotmail.com>.
 * All rights reserved.
 * SPDX-License-Identifier: BUSL-1.1
 */

package schemacrawler.tools.ai.mcpserver.server.test;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import schemacrawler.schemacrawler.exceptions.ExecutionRuntimeException;
import schemacrawler.tools.ai.mcpserver.server.ErrorStateCheck;
import schemacrawler.tools.ai.mcpserver.server.ServerHealth;

public class ErrorStateCheckTest {

  @Test
  public void failIfInErrorStateInErrorState() {
    final ServerHealth serverHealth = mock(ServerHealth.class);
    when(serverHealth.isInErrorState()).thenReturn(true);

    final ExecutionRuntimeException e =
        assertThrows(
            ExecutionRuntimeException.class,
            () -> ErrorStateCheck.failIfInErrorState(serverHealth));
    assertThat(e.getMessage(), is(ErrorStateCheck.ERROR_MESSAGE));
    assertThat(e.getMessage(), containsString("in an error state"));
  }

  @Test
  public void failIfInErrorStateNormalState() {
    final ServerHealth serverHealth = mock(ServerHealth.class);
    when(serverHealth.isInErrorState()).thenReturn(false);

    assertDoesNotThrow(() -> ErrorStateCheck.failIfInErrorState(serverHealth));
  }

  @Test
  public void failIfInErrorStateNullHealth() {
    assertThrows(NullPointerException.class, () -> ErrorStateCheck.failIfInErrorState(null));
  }
}
