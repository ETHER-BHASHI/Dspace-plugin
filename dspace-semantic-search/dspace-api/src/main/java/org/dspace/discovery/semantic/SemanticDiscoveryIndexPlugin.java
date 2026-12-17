/**
 * The contents of this file are subject to the license and copyright
 * detailed in the LICENSE and NOTICE files at the root of the source
 * tree and available online at
 *
 * http://www.dspace.org/license/
 */
package org.dspace.discovery.semantic;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.solr.common.SolrInputDocument;
import org.dspace.content.Item;
import org.dspace.content.MetadataValue;
import org.dspace.content.service.ItemService;
import org.dspace.core.Context;
import org.dspace.discovery.IndexableObject;
import org.dspace.discovery.SolrServiceIndexPlugin;
import org.dspace.discovery.indexobject.IndexableItem;
import org.dspace.services.ConfigurationService;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Discovery indexing hook that syncs archived DSpace {@link Item} metadata
 * into the configured {@link VectorIndexClient} during {@code index-discovery}.
 */
public class SemanticDiscoveryIndexPlugin implements SolrServiceIndexPlugin {

    private static final Logger log = LogManager.getLogger(SemanticDiscoveryIndexPlugin.class);

    private static final String[] DEFAULT_FIELDS = {
        "dc.title",
        "dc.description.abstract",
        "dc.subject",
        "dc.contributor.author"
    };

    @Autowired
    private ConfigurationService configurationService;

    @Autowired
    private ItemService itemService;

    @Autowired
    private VectorIndexClient vectorIndexClient;

    @Override
    public void additionalIndex(Context context, IndexableObject<?, ?> indexableObject, SolrInputDocument document) {
        if (!configurationService.getBooleanProperty("semantic.enabled", false)) {
            return;
        }
        if (!(indexableObject instanceof IndexableItem indexableItem)) {
            return;
        }

        Item item = indexableItem.getIndexedObject();
        if (item == null) {
            return;
        }

        String uniqueId = indexableObject.getUniqueIdentifier();
        if (!item.isArchived() || item.isWithdrawn()) {
            deleteSafely(uniqueId);
            return;
        }

        String canonicalText = buildCanonicalMetadataText(item);
        if (StringUtils.isBlank(canonicalText)) {
            return;
        }

        try {
            vectorIndexClient.upsert(uniqueId, item.getHandle(), item.getName(), canonicalText);
        } catch (IOException ex) {
            // Log without aborting core Solr Discovery indexing
            log.warn("Semantic vector indexing skipped for item {}: {}", item.getHandle(), ex.getMessage());
        }
    }

    protected String buildCanonicalMetadataText(Item item) {
        String[] fields = configurationService.getArrayProperty("semantic.index.fields");
        if (fields == null || fields.length == 0) {
            fields = DEFAULT_FIELDS;
        }
        int maxChars = configurationService.getIntProperty("semantic.index.maxChars", 6000);

        StringBuilder builder = new StringBuilder();
        for (String field : Arrays.asList(fields)) {
            String[] parts = field.trim().split("\\.");
            String schema = parts.length > 0 ? parts[0] : "dc";
            String element = parts.length > 1 ? parts[1] : null;
            String qualifier = parts.length > 2 ? parts[2] : null;

            List<MetadataValue> values = itemService.getMetadata(item, schema, element, qualifier, Item.ANY);
            if (!values.isEmpty()) {
                String joined = values.stream()
                    .map(MetadataValue::getValue)
                    .filter(StringUtils::isNotBlank)
                    .collect(Collectors.joining("; "));
                if (StringUtils.isNotBlank(joined)) {
                    builder.append(field).append(": ").append(joined).append("\n");
                }
            }
        }

        String text = builder.toString().trim();
        return text.length() > maxChars ? text.substring(0, maxChars) : text;
    }

    private void deleteSafely(String uniqueId) {
        try {
            vectorIndexClient.delete(uniqueId);
        } catch (IOException ex) {
            log.debug("Failed to delete semantic vector for {}: {}", uniqueId, ex.getMessage());
        }
    }
}
