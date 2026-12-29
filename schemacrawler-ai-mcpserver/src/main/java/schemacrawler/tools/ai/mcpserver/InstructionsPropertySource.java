/*
 * SchemaCrawler AI
 * http://www.schemacrawler.com
 * Copyright (c) 2000-2027, Sualeh Fatehi <sualeh@hotmail.com>.
 * All rights reserved.
 * SPDX-License-Identifier: BUSL-1.1
 */

package schemacrawler.tools.ai.mcpserver;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.stream.Collectors.joining;
import static us.fatehi.utility.Utility.isBlank;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import org.springframework.core.env.MapPropertySource;
import schemacrawler.tools.ai.utility.VocabularyTerms;
import schemacrawler.vocabulary.TermUsage;
import schemacrawler.vocabulary.Vocabulary;
import us.fatehi.utility.ioresource.ClasspathInputResource;

public class InstructionsPropertySource extends MapPropertySource {

  private static final String INSTRUCTIONS_PROPERTY = "spring.ai.mcp.server.instructions";

  private static String createDatabaseServerDescription(final String databaseDescription) {
    if (isBlank(databaseDescription)) {
      return "";
    }

    return """
    # Database Server Description

    The description of this database server is:
    %s

    """
        .formatted(databaseDescription);
  }

  private static String createTermsSection(final Vocabulary vocabulary) {
    final List<TermUsage> terms = VocabularyTerms.displayTerms(vocabulary);
    if (terms.isEmpty()) {
      return "";
    }
    final String termList =
        terms.stream()
            .map(term -> "%s (%d)".formatted(term.word(), term.count()))
            .collect(joining(", "));
    return """

    # Terms Used in This Database

    %s

    %s
    """
        .formatted(VocabularyTerms.USAGE_SENTENCE, termList);
  }

  private static String instructions(
      final boolean isInErrorState, final String databaseDescription, final Vocabulary vocabulary) {
    final String instructions;
    final String toolUsageGuide = toolUsageGuide();
    if (isInErrorState) {
      instructions =
          """
          The SchemaCrawler AI MCP Server could not connect to the database.
          MCP tool calls will not return reliable results.
          However, note that tool listings and other MCP server features
          are available.
          """;
    } else {
      final String databaseServerDescription = createDatabaseServerDescription(databaseDescription);
      final String vocabularySection = createTermsSection(vocabulary);
      instructions = databaseServerDescription + toolUsageGuide + vocabularySection;
    }
    return instructions;
  }

  private static String toolUsageGuide() {
    try (final BufferedReader reader =
        new ClasspathInputResource("tool-usage-guide.md").openNewInputReader(UTF_8)) {
      return reader.lines().collect(joining("\n"));
    } catch (final IOException e) {
      throw new UncheckedIOException("Could not read tool usage guide", e);
    }
  }

  public InstructionsPropertySource(
      final boolean isInErrorState, final String databaseDescription, final Vocabulary vocabulary) {
    super(
        "mcpServerInstructions",
        Map.of(
            INSTRUCTIONS_PROPERTY, instructions(isInErrorState, databaseDescription, vocabulary)));
  }
}
