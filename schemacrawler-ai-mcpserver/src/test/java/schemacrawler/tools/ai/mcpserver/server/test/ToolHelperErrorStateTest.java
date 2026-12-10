/*
 * SchemaCrawler AI
 * http://www.schemacrawler.com
 * Copyright (c) 2000-2027, Sualeh Fatehi <sualeh@hotmail.com>.
 * All rights reserved.
 * SPDX-License-Identifier: BUSL-1.1
 */

package schemacrawler.tools.ai.mcpserver.server.test;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import schemacrawler.tools.ai.mcpserver.server.DatabaseIdentity;
import schemacrawler.tools.ai.mcpserver.server.ErrorStateCheck;
import schemacrawler.tools.ai.mcpserver.server.ServerHealth;
import schemacrawler.tools.ai.mcpserver.server.ToolHelper;
import schemacrawler.tools.ai.mcpserver.server.test.ToolHelperTest.TrivialFunctionDefinition;

/** In the error state there is no catalog, but tools are still defined and fail when called. */
public class ToolHelperErrorStateTest {

  @Test
  public void toolsAreListedAndFailInErrorState() {
    final ServerHealth serverHealth = mock(ServerHealth.class);
    when(serverHealth.isInErrorState()).thenReturn(true);
    final ToolHelper toolHelper = new ToolHelper();
    ReflectionTestUtils.setField(toolHelper, "serverHealth", serverHealth);
    ReflectionTestUtils.setField(toolHelper, "databaseIdentity", DatabaseIdentity.empty());

    final SyncToolSpecification specification =
        toolHelper.toSyncToolSpecification(new TrivialFunctionDefinition());

    assertThat(specification.tool().name(), is("trivial"));

    final CallToolRequest request =
        CallToolRequest.builder("trivial").arguments(Collections.emptyMap()).build();
    final CallToolResult result = specification.callHandler().apply(null, request);
    assertThat(result.isError(), is(true));
    assertThat(result.content(), hasSize(1));
    assertThat(
        ((TextContent) result.content().getFirst()).text(), is(ErrorStateCheck.ERROR_MESSAGE));
  }
}
