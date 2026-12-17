/**
 * The contents of this file are subject to the license and copyright
 * detailed in the LICENSE and NOTICE files at the root of the source
 * tree and available online at
 *
 * http://www.dspace.org/license/
 */
package org.dspace.app.rest;

import jakarta.servlet.http.HttpServletRequest;
import org.dspace.app.rest.utils.ContextUtil;
import org.dspace.core.Context;
import org.dspace.discovery.semantic.HybridSemanticSearchService;
import org.dspace.discovery.semantic.HybridSemanticSearchService.SearchMode;
import org.dspace.discovery.semantic.SemanticSearchHit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * REST endpoint exposing hybrid lexical + FAISS semantic Discovery search.
 */
@RestController
@RequestMapping("/api/discover/semantic")
public class SemanticSearchRestController {

    @Autowired
    private HybridSemanticSearchService semanticSearchService;

    @GetMapping
    public ResponseEntity<Map<String, Object>> search(
            HttpServletRequest request,
            @RequestParam("query") String query,
            @RequestParam(value = "mode", defaultValue = "hybrid") String mode,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) throws Exception {

        Context context = ContextUtil.obtainContext(request);
        SearchMode parsedMode = parseMode(mode);
        List<SemanticSearchHit> hits = semanticSearchService.search(context, query, parsedMode, page, size);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("query", query);
        body.put("mode", parsedMode.name().toLowerCase(Locale.ROOT));
        body.put("page", page);
        body.put("size", size);
        body.put("results", hits);
        return ResponseEntity.ok(body);
    }

    private static SearchMode parseMode(String mode) {
        if ("semantic".equalsIgnoreCase(mode)) {
            return SearchMode.SEMANTIC;
        }
        if ("lexical".equalsIgnoreCase(mode)) {
            return SearchMode.LEXICAL;
        }
        return SearchMode.HYBRID;
    }
}
