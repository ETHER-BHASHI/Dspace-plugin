/**
 * The contents of this file are subject to the license and copyright
 * detailed in the LICENSE and NOTICE files at the root of the source
 * tree and available online at
 *
 * http://www.dspace.org/license/
 */
package org.dspace.discovery.semantic;

import org.apache.commons.lang3.StringUtils;
import org.apache.solr.client.solrj.SolrQuery;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.response.QueryResponse;
import org.apache.solr.common.SolrDocument;
import org.dspace.authorize.service.AuthorizeService;
import org.dspace.content.DSpaceObject;
import org.dspace.core.Context;
import org.dspace.discovery.DiscoverQuery;
import org.dspace.discovery.DiscoverResult;
import org.dspace.discovery.IndexableObject;
import org.dspace.discovery.SearchService;
import org.dspace.discovery.SearchServiceException;
import org.dspace.discovery.SolrSearchCore;
import org.dspace.eperson.Group;
import org.dspace.eperson.service.GroupService;
import org.dspace.services.ConfigurationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Default {@link HybridSemanticSearchService} implementation fusing DSpace Discovery
 * BM25 results with local FAISS vector hits using Reciprocal Rank Fusion (RRF).
 */
@Service
public class HybridSemanticSearchServiceImpl implements HybridSemanticSearchService {

    @Autowired
    private VectorIndexClient vectorIndexClient;

    @Autowired
    private SearchService discoverySearchService;

    @Autowired
    private SolrSearchCore solrSearchCore;

    @Autowired
    private ConfigurationService configurationService;

    @Autowired
    private AuthorizeService authorizeService;

    @Autowired
    private GroupService groupService;

    @Override
    public List<SemanticSearchHit> search(Context context, String query, SearchMode mode, int page, int size)
            throws IOException, SearchServiceException {

        if (StringUtils.isBlank(query)) {
            return List.of();
        }

        SearchMode effectiveMode = mode == null ? SearchMode.HYBRID : mode;
        boolean semanticEnabled = configurationService.getBooleanProperty("semantic.enabled", false);
        if (!semanticEnabled && effectiveMode != SearchMode.LEXICAL) {
            effectiveMode = SearchMode.LEXICAL;
        }

        int topK = configurationService.getIntProperty("semantic.knn.topK", 40);
        int rrfK = configurationService.getIntProperty("semantic.hybrid.rrf.k", 60);
        double alpha = configurationService.getDoubleProperty("semantic.hybrid.alpha", 0.65);
        double minScore = configurationService.getDoubleProperty("semantic.similarity.threshold", 0.25);

        Map<String, SemanticSearchHit> merged = new LinkedHashMap<>();

        if (effectiveMode == SearchMode.LEXICAL || effectiveMode == SearchMode.HYBRID) {
            DiscoverQuery dq = new DiscoverQuery();
            dq.setQuery(query);
            dq.setMaxResults(topK);
            DiscoverResult lexicalResult = discoverySearchService.search(context, dq);

            int rank = 1;
            for (IndexableObject<?, ?> idxObj : lexicalResult.getIndexableObjects()) {
                String uniqueId = idxObj.getUniqueIdentifier();
                SemanticSearchHit hit = merged.computeIfAbsent(uniqueId, SemanticSearchHit::new);
                hit.setLexicalRank(rank);
                hit.setLexicalScore(1.0 / rank);
                if (idxObj.getIndexedObject() instanceof DSpaceObject dso) {
                    hit.setHandle(dso.getHandle());
                    hit.setTitle(dso.getName());
                }
                rank++;
            }
        }

        if (effectiveMode == SearchMode.SEMANTIC || effectiveMode == SearchMode.HYBRID) {
            double threshold = effectiveMode == SearchMode.SEMANTIC ? minScore : 0.0;
            List<VectorIndexClient.VectorMatch> vectorHits = vectorIndexClient.search(query, topK, threshold);

            boolean enforceAcl = configurationService.getBooleanProperty("semantic.security.enforceResourcePolicies", true);
            Set<String> allowedIds = enforceAcl ? filterAuthorizedUniqueIds(context, vectorHits) : null;

            int rank = 1;
            for (VectorIndexClient.VectorMatch match : vectorHits) {
                if (allowedIds != null && !allowedIds.contains(match.uniqueId())) {
                    continue;
                }
                SemanticSearchHit hit = merged.computeIfAbsent(match.uniqueId(), SemanticSearchHit::new);
                hit.setSemanticRank(rank);
                hit.setSemanticScore(match.score());
                if (hit.getHandle() == null) {
                    hit.setHandle(match.handle());
                }
                if (hit.getTitle() == null) {
                    hit.setTitle(match.title());
                }
                rank++;
            }
        }

        for (SemanticSearchHit hit : merged.values()) {
            double lexicalPart = hit.getLexicalRank() != null
                ? (1.0 - alpha) * (1.0 / (rrfK + hit.getLexicalRank()))
                : 0.0;
            double semanticPart = hit.getSemanticRank() != null
                ? alpha * (1.0 / (rrfK + hit.getSemanticRank()))
                : 0.0;
            hit.setRrfScore(lexicalPart + semanticPart);
        }

        List<SemanticSearchHit> ranked = new ArrayList<>(merged.values());
        ranked.sort(Comparator.comparingDouble(SemanticSearchHit::getRrfScore).reversed());

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, size);
        int fromIndex = Math.min(safePage * safeSize, ranked.size());
        int toIndex = Math.min(fromIndex + safeSize, ranked.size());
        return ranked.subList(fromIndex, toIndex);
    }

    protected Set<String> filterAuthorizedUniqueIds(Context context, List<VectorIndexClient.VectorMatch> candidates)
            throws SearchServiceException {
        Set<String> allowed = new HashSet<>();
        if (candidates.isEmpty()) {
            return allowed;
        }

        try {
            StringBuilder idQuery = new StringBuilder("search.uniqueid:(");
            for (int i = 0; i < candidates.size(); i++) {
                if (i > 0) {
                    idQuery.append(" OR ");
                }
                idQuery.append("\"").append(escapeSolrChars(candidates.get(i).uniqueId())).append("\"");
            }
            idQuery.append(")");

            SolrQuery solrQuery = new SolrQuery(idQuery.toString());
            solrQuery.setRows(candidates.size());
            solrQuery.setFields("search.uniqueid");

            if (context == null || context.getCurrentUser() == null) {
                solrQuery.addFilterQuery("read:(g0)");
            } else if (!authorizeService.isAdmin(context)) {
                StringBuilder acl = new StringBuilder("read:(g0 OR e" + context.getCurrentUser().getID());
                for (Group group : groupService.allMemberGroups(context, context.getCurrentUser())) {
                    acl.append(" OR g").append(group.getID());
                }
                acl.append(")");
                solrQuery.addFilterQuery(acl.toString());
            }

            QueryResponse response = solrSearchCore.getSolr().query(solrQuery);
            for (SolrDocument doc : response.getResults()) {
                Object uid = doc.getFieldValue("search.uniqueid");
                if (uid != null) {
                    allowed.add(uid.toString());
                }
            }
            return allowed;
        } catch (SolrServerException | IOException | SQLException ex) {
            throw new SearchServiceException("Failed to verify ResourcePolicy permissions for semantic candidates", ex);
        }
    }

    private static String escapeSolrChars(String input) {
        return input.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
