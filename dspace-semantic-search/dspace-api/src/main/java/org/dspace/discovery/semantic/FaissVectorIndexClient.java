/**
 * The contents of this file are subject to the license and copyright
 * detailed in the LICENSE and NOTICE files at the root of the source
 * tree and available online at
 *
 * http://www.dspace.org/license/
 */
package org.dspace.discovery.semantic;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.apache.commons.lang3.StringUtils;
import org.dspace.services.ConfigurationService;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * {@link VectorIndexClient} implementation backed by the local key-free
 * FAISS + Sentence-Transformers HTTP service.
 */
public class FaissVectorIndexClient implements VectorIndexClient {

    @Autowired
    private ConfigurationService configurationService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private HttpClient httpClient;
    private String baseUrl;
    private int timeoutMs;

    @PostConstruct
    public void init() {
        this.baseUrl = StringUtils.stripEnd(
            configurationService.getProperty("semantic.faiss.url", "http://localhost:8090"),
            "/"
        );
        this.timeoutMs = configurationService.getIntProperty("semantic.timeout.ms", 8000);
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(timeoutMs))
            .build();
    }

    @Override
    public void upsert(String uniqueId, String handle, String title, String text) throws IOException {
        Map<String, Object> payload = Map.of(
            "unique_id", uniqueId,
            "handle", StringUtils.defaultString(handle),
            "title", StringUtils.defaultString(title),
            "text", text
        );
        postJson("/index", payload);
    }

    @Override
    public void delete(String uniqueId) throws IOException {
        String encodedId = URLEncoder.encode(uniqueId, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/index/" + encodedId))
            .timeout(Duration.ofMillis(timeoutMs))
            .DELETE()
            .build();
        send(request);
    }

    @Override
    public List<VectorMatch> search(String query, int topK, double minScore) throws IOException {
        Map<String, Object> payload = Map.of(
            "query", query,
            "top_k", topK,
            "min_score", minScore
        );
        JsonNode root = postJson("/search", payload);
        List<VectorMatch> matches = new ArrayList<>();
        for (JsonNode node : root.path("results")) {
            matches.add(new VectorMatch(
                node.path("unique_id").asText(),
                node.path("handle").asText(null),
                node.path("title").asText(null),
                node.path("score").asDouble()
            ));
        }
        return matches;
    }

    @Override
    public boolean isHealthy() {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/health"))
            .timeout(Duration.ofMillis(Math.min(timeoutMs, 2000)))
            .GET()
            .build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200;
        } catch (IOException ex) {
            return false;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private JsonNode postJson(String path, Map<String, Object> payload) throws IOException {
        String body = objectMapper.writeValueAsString(payload);
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + path))
            .timeout(Duration.ofMillis(timeoutMs))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();
        String responseBody = send(request);
        return objectMapper.readTree(responseBody);
    }

    private String send(HttpRequest request) throws IOException {
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                throw new IOException("FAISS service error (" + response.statusCode() + "): " + response.body());
            }
            return response.body();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("FAISS request interrupted", ex);
        }
    }
}
