/*
 * SchemaCrawler AI
 * http://www.schemacrawler.com
 * Copyright (c) 2000-2027, Sualeh Fatehi <sualeh@hotmail.com>.
 * All rights reserved.
 * SPDX-License-Identifier: BUSL-1.1
 */

package schemacrawler.tools.ai.model;

import static java.util.Objects.requireNonNull;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.io.Serial;
import java.io.Serializable;
import schemacrawler.vocabulary.VocabularyTerm;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * A vocabulary term that a table uses, with the number of objects in the database that use it. The
 * stem of the term is not shown.
 *
 * @param word Word to show
 * @param objects Number of distinct objects in the database that use the term
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@JsonPropertyOrder({"word", "objects"})
public record TermDocument(String word, int objects) implements Serializable {

  @Serial private static final long serialVersionUID = 4319625748192057322L;

  public TermDocument(final VocabularyTerm term) {
    this(requireNonNull(term, "No term provided").word(), term.objectCount());
  }
}
