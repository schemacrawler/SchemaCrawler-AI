/*
 * SchemaCrawler AI
 * http://www.schemacrawler.com
 * Copyright (c) 2000-2027, Sualeh Fatehi <sualeh@hotmail.com>.
 * All rights reserved.
 * SPDX-License-Identifier: BUSL-1.1
 */

package schemacrawler.tools.ai.mcpserver;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.MatcherAssert.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import schemacrawler.tools.ai.mcpserver.server.DatabaseIdentity;
import schemacrawler.tools.ai.mcpserver.test.TestVocabularies;
import schemacrawler.tools.ai.mcpserver.utility.VocabularyTerms;
import schemacrawler.vocabulary.Vocabulary;
import schemacrawler.vocabulary.VocabularyTerm;

public class InstructionsPropertySourceTest {

  private static final String INSTRUCTIONS_PROPERTY = "spring.ai.mcp.server.instructions";
  private static final String TERMS_HEADER = "# Terms Used in This Database";

  private static String instructions(final boolean inError, final Vocabulary vocabulary) {
    return (String)
        new InstructionsPropertySource(inError, DatabaseIdentity.empty(), vocabulary)
            .getProperty(INSTRUCTIONS_PROPERTY);
  }

  private static String termText(final VocabularyTerm term) {
    return "%s (%d)".formatted(term.word(), term.objectCount());
  }

  @Test
  public void errorState() {
    assertThat(instructions(true, TestVocabularies.trusted(12)), not(containsString(TERMS_HEADER)));
  }

  @Test
  public void trustedVocabulary() {
    final String without = instructions(false, null);
    final Vocabulary vocabulary = TestVocabularies.trusted(50);
    final List<VocabularyTerm> terms = vocabulary.terms();
    assertThat(terms.size() > VocabularyTerms.DISPLAY_TERM_LIMIT, is(true));
    final String with = instructions(false, vocabulary);

    assertThat(with, containsString(TERMS_HEADER));
    assertThat(with, containsString(VocabularyTerms.USAGE_SENTENCE));
    assertThat(with, containsString(termText(terms.get(0)) + ", " + termText(terms.get(1))));
    assertThat(with, containsString(termText(terms.get(VocabularyTerms.DISPLAY_TERM_LIMIT - 1))));
    // Capped
    assertThat(
        with, not(containsString(", " + termText(terms.get(VocabularyTerms.DISPLAY_TERM_LIMIT)))));
    // Rest of the instructions are unchanged
    assertThat(with.startsWith(without), is(true));
  }

  @Test
  public void untrustedVocabulary() {
    assertThat(instructions(false, TestVocabularies.untrusted()), is(instructions(false, null)));
  }
}
