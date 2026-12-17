/**
 * The contents of this file are subject to the license and copyright
 * detailed in the LICENSE and NOTICE files at the root of the source
 * tree and available online at
 *
 * http://www.dspace.org/license/
 */
package org.dspace.discovery.semantic;

import org.dspace.core.Context;
import org.dspace.discovery.SearchServiceException;

import java.io.IOException;
import java.util.List;

/**
 * Service interface for hybrid lexical + semantic search over DSpace Discovery items.
 */
public interface HybridSemanticSearchService {

    enum SearchMode {
        HYBRID,
        SEMANTIC,
        LEXICAL
    }

    /**
     * Execute a search query in lexical, semantic, or hybrid RRF mode while respecting
     * the caller's DSpace {@link Context} ResourcePolicy permissions.
     */
    List<SemanticSearchHit> search(Context context, String query, SearchMode mode, int page, int size)
        throws IOException, SearchServiceException;
}
