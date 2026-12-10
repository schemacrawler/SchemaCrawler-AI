/*
 * SchemaCrawler AI
 * http://www.schemacrawler.com
 * Copyright (c) 2000-2027, Sualeh Fatehi <sualeh@hotmail.com>.
 * All rights reserved.
 * SPDX-License-Identifier: BUSL-1.1
 */

package schemacrawler.tools.ai.mcpserver.server;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Objects.requireNonNull;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
import static schemacrawler.tools.ai.mcpserver.server.ErrorStateCheck.failIfInErrorState;
import static us.fatehi.utility.Utility.trimToEmpty;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.springframework.ai.mcp.annotation.McpArg;
import org.springframework.ai.mcp.annotation.McpResource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriUtils;
import schemacrawler.ermodel.model.ERModel;
import schemacrawler.filter.CatalogSearcher;
import schemacrawler.filter.NamedObjectFilter;
import schemacrawler.filter.NamedObjectFilters;
import schemacrawler.importance.model.ImportanceModel;
import schemacrawler.schema.Catalog;
import schemacrawler.schema.DatabaseObject;
import schemacrawler.schema.NamedObject;
import schemacrawler.schema.Routine;
import schemacrawler.schema.Table;
import schemacrawler.schemacrawler.exceptions.ExecutionRuntimeException;
import schemacrawler.tools.ai.model.AdditionalRoutineDetails;
import schemacrawler.tools.ai.model.AdditionalTableDetails;
import schemacrawler.tools.ai.model.CompactCatalogBuilder;
import schemacrawler.tools.ai.model.RoutineDocument;
import schemacrawler.tools.ai.model.TableDocument;

@Service
public class ResourceProvider {

  /**
   * Gets the names to look for, for the value of a resource URI variable. The MCP library passes
   * the variable as it appears in the URI, so a name that was percent-encoded, as in the URIs of
   * {@link schemacrawler.utility.identity.ObjectId}, is decoded first. The name as given is kept as
   * a fallback, for a name that really contains a percent sign.
   */
  private static Set<String> candidateNames(final String databaseObjectName) {
    final Set<String> candidates = new LinkedHashSet<>();
    final String literalName = trimToEmpty(databaseObjectName);
    try {
      candidates.add(UriUtils.decode(literalName, UTF_8));
    } catch (final IllegalArgumentException e) {
      // Not a valid percent-encoding, so only the literal name applies
    }
    candidates.add(literalName);
    return candidates;
  }

  /**
   * Matches a resource identifier exactly and literally against either an object's simple name or
   * full name.
   *
   * <p>This preserves the MCP resource lookup contract: identifiers are not user-supplied regular
   * expressions, a simple name remains valid, and ambiguous results are rejected by the caller. (In
   * contrast, {@link NamedObjectFilters#fullName} accepts an inclusion rule and only considers full
   * names. The component filters remain case-insensitive, and the full-name filter also accepts
   * quoted identifier forms.)
   *
   * @param databaseObjectName resource identifier to match
   * @return a literal simple-name-or-full-name filter
   */
  private static NamedObjectFilter<NamedObject> exactNameOrFullNameFilter(
      final String databaseObjectName) {
    // Quote user input so a literal database-object name is never interpreted as a
    // regex
    final String exactNameRegex = Pattern.quote(trimToEmpty(databaseObjectName));
    return NamedObjectFilters.nameRegex(exactNameRegex)
            .or(NamedObjectFilters.fullNameRegex(exactNameRegex))
        ::test;
  }

  @Autowired private ServerHealth serverHealth;

  // The catalog and ER model are not provided in the error state
  @Autowired(required = false)
  private Catalog catalog;

  @Autowired(required = false)
  private ERModel erModel;

  // The importance model owns the schema vocabulary, and is not provided in the error state
  @Autowired(required = false)
  private ImportanceModel importanceModel;

  @McpResource(
      uri = "catalog://routines/{routine_name}",
      name = "routine-details",
      title = "Routine metadata details",
      description = "Provides detailed database metadata for the specified routine, as JSON.",
      mimeType = APPLICATION_JSON_VALUE)
  public String getRoutineDetails(
      @McpArg(name = "routine_name", description = "Fully-qualified routine name.", required = true)
          final String routineName) {

    failIfInErrorState(serverHealth);

    final Routine routine =
        lookupDatabaseObject(routineName, CatalogSearcher.search(catalog)::findRoutines);
    final EnumSet<AdditionalRoutineDetails> allRoutineDetails =
        EnumSet.allOf(AdditionalRoutineDetails.class);
    final RoutineDocument document =
        CompactCatalogBuilder.builder(catalog, erModel)
            .withAdditionalRoutineDetails(allRoutineDetails)
            .buildRoutineDocument(routine);
    return document.toObjectNode().toPrettyString();
  }

  @McpResource(
      uri = "catalog://tables/{table_name}",
      name = "table-details",
      title = "Table metadata details",
      description = "Provides detailed database metadata for the specified table, as JSON.",
      mimeType = APPLICATION_JSON_VALUE)
  public String getTableDetails(
      @McpArg(name = "table_name", description = "Fully-qualified table name.", required = true)
          final String tableName) {

    failIfInErrorState(serverHealth);

    final Table table =
        lookupDatabaseObject(tableName, CatalogSearcher.search(catalog)::findTables);
    final EnumSet<AdditionalTableDetails> allTableDetails =
        EnumSet.allOf(AdditionalTableDetails.class);
    final TableDocument document =
        CompactCatalogBuilder.builder(catalog, erModel)
            .withAdditionalTableDetails(allTableDetails)
            .withVocabulary(importanceModel == null ? null : importanceModel.getVocabulary())
            .buildTableDocument(table);
    return document.toObjectNode().toPrettyString();
  }

  private <DO extends DatabaseObject> DO lookupDatabaseObject(
      final String databaseObjectName,
      final Function<NamedObjectFilter<NamedObject>, Collection<DO>> finder) {

    requireNonNull(finder, "No search provided");

    Collection<DO> databaseObjects = Collections.emptyList();
    for (final String candidateName : candidateNames(databaseObjectName)) {
      databaseObjects = finder.apply(exactNameOrFullNameFilter(candidateName));
      if (!databaseObjects.isEmpty()) {
        break;
      }
    }

    if (databaseObjects.isEmpty()) {
      throw new ExecutionRuntimeException("<%s> not found".formatted(databaseObjectName));
    }
    if (databaseObjects.size() > 1) {
      throw new ExecutionRuntimeException(
          "<%s> has too many matches - provide a fully-qualified name"
              .formatted(databaseObjectName));
    }

    return databaseObjects.iterator().next();
  }
}
