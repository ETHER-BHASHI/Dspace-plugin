/**
 * The contents of this file are subject to the license and copyright
 * detailed in the LICENSE and NOTICE files at the root of the source
 * tree and available online at
 *
 * http://www.dspace.org/license/
 */
package org.dspace.discovery.semantic;

import java.io.IOException;
import java.util.List;

/**
 * Service provider interface for indexing and querying dense semantic vectors
 * outside or alongside DSpace's primary Apache Solr Discovery core.
 */
public interface VectorIndexClient {

    /**
     * Insert or update an item's semantic representation in the vector index.
     *
     * @param uniqueId DSpace Discovery unique identifier (e.g. "Item-<uuid>")
     * @param handle   DSpace persistent handle (nullable)
     * @param title    Item display title (nullable)
     * @param text     Canonical concatenated metadata text to embed
     * @throws IOException if the vector backend cannot be reached
     */
    void upsert(String uniqueId, String handle, String title, String text) throws IOException;

    /**
     * Remove an item from the vector index when withdrawn, made private, or deleted.
     *
     * @param uniqueId DSpace Discovery unique identifier
     * @throws IOException if the vector backend cannot be reached
     */
    void delete(String uniqueId) throws IOException;

    /**
     * Query the nearest semantic neighbors for a natural-language search string.
     *
     * @param query    User search text
     * @param topK     Maximum candidate count to return
     * @param minScore Minimum cosine similarity threshold in [0.0, 1.0]
     * @return Ranked semantic candidates ordered by descending similarity
     * @throws IOException if the vector backend cannot be reached
     */
    List<VectorMatch> search(String query, int topK, double minScore) throws IOException;

    /**
     * Lightweight liveness check used by DSpace health indicators and CLI tools.
     *
     * @return true if the vector service responds cleanly
     */
    boolean isHealthy();

    record VectorMatch(String uniqueId, String handle, String title, double score) {}
}
