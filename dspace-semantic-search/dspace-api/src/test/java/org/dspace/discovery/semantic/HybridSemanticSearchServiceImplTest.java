/**
 * The contents of this file are subject to the license and copyright
 * detailed in the LICENSE and NOTICE files at the root of the source
 * tree and available online at
 *
 * http://www.dspace.org/license/
 */
package org.dspace.discovery.semantic;

import org.dspace.authorize.service.AuthorizeService;
import org.dspace.core.Context;
import org.dspace.discovery.DiscoverQuery;
import org.dspace.discovery.DiscoverResult;
import org.dspace.discovery.SearchService;
import org.dspace.discovery.SolrSearchCore;
import org.dspace.eperson.service.GroupService;
import org.dspace.services.ConfigurationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HybridSemanticSearchServiceImplTest {

    @Mock
    private VectorIndexClient vectorIndexClient;

    @Mock
    private SearchService discoverySearchService;

    @Mock
    private SolrSearchCore solrSearchCore;

    @Mock
    private ConfigurationService configurationService;

    @Mock
    private AuthorizeService authorizeService;

    @Mock
    private GroupService groupService;

    @Mock
    private Context context;

    @InjectMocks
    private HybridSemanticSearchServiceImpl service;

    @BeforeEach
    void setUp() {
        lenient().when(configurationService.getBooleanProperty("semantic.enabled", false)).thenReturn(true);
        lenient().when(configurationService.getIntProperty("semantic.knn.topK", 40)).thenReturn(20);
        lenient().when(configurationService.getIntProperty("semantic.hybrid.rrf.k", 60)).thenReturn(60);
        lenient().when(configurationService.getDoubleProperty("semantic.hybrid.alpha", 0.65)).thenReturn(0.7);
        lenient().when(configurationService.getDoubleProperty("semantic.similarity.threshold", 0.25)).thenReturn(0.25);
        lenient().when(configurationService.getBooleanProperty("semantic.security.enforceResourcePolicies", true))
            .thenReturn(false);
    }

    @Test
    void returnsEmptyListForBlankQuery() throws Exception {
        List<SemanticSearchHit> hits = service.search(context, "   ", HybridSemanticSearchService.SearchMode.HYBRID, 0, 10);
        assertTrue(hits.isEmpty());
        verify(vectorIndexClient, never()).search(anyString(), anyInt(), anyDouble());
    }

    @Test
    void fallsBackToLexicalWhenSemanticDisabled() throws Exception {
        when(configurationService.getBooleanProperty("semantic.enabled", false)).thenReturn(false);
        DiscoverResult emptyResult = new DiscoverResult();
        when(discoverySearchService.search(any(Context.class), any(DiscoverQuery.class))).thenReturn(emptyResult);

        service.search(context, "drought forecast", HybridSemanticSearchService.SearchMode.HYBRID, 0, 10);

        verify(discoverySearchService).search(any(Context.class), any(DiscoverQuery.class));
        verify(vectorIndexClient, never()).search(anyString(), anyInt(), anyDouble());
    }

    @Test
    void ordersSemanticHitsBySimilarityInSemanticMode() throws Exception {
        when(vectorIndexClient.search("crop failure", 20, 0.25)).thenReturn(List.of(
            new VectorIndexClient.VectorMatch("Item-1", "123456789/1", "Agronomic Drought CNN", 0.72),
            new VectorIndexClient.VectorMatch("Item-2", "123456789/2", "Soil Moisture Sensors", 0.51)
        ));

        List<SemanticSearchHit> hits = service.search(
            context,
            "crop failure",
            HybridSemanticSearchService.SearchMode.SEMANTIC,
            0,
            10
        );

        assertEquals(2, hits.size());
        assertEquals("Item-1", hits.get(0).getUniqueId());
        assertEquals(1, hits.get(0).getSemanticRank());
        assertEquals(0.72, hits.get(0).getSemanticScore());
        assertTrue(hits.get(0).getRrfScore() > hits.get(1).getRrfScore());
    }
}
