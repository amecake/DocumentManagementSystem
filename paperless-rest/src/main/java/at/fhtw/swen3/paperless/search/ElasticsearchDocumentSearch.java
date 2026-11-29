package at.fhtw.swen3.paperless.search;

import at.fhtw.swen3.paperless.exception.SearchUnavailableException;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Searches the OCR text in Elasticsearch: a fuzzy match (typos) or a prefix match ("Hel" finds "Hello"). */
@Component
public class ElasticsearchDocumentSearch implements DocumentSearch {

    private static final int MAX_HITS = 100;

    private final RestClient client;
    private final String index;

    public ElasticsearchDocumentSearch(RestClient elasticsearchRestClient,
                                       @Value("${elasticsearch.index:documents}") String index) {
        this.client = elasticsearchRestClient;
        this.index = index;
    }

    @Override
    public List<Long> searchIds(String query) {
        Map<String, Object> body = Map.of(
                "size", MAX_HITS,
                "_source", false,
                "query", Map.of("bool", Map.of(
                        "should", List.of(
                                Map.of("match", Map.of("content", Map.of("query", query, "fuzziness", "AUTO"))),
                                Map.of("match_bool_prefix", Map.of("content", query))),
                        "minimum_should_match", 1)));
        try {
            JsonNode response = client.post()
                    .uri("/{index}/_search", index)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            return ids(response);
        } catch (HttpClientErrorException.NotFound noIndexYet) {
            // the index is created with the first indexed document
            return List.of();
        } catch (RestClientException ex) {
            throw new SearchUnavailableException("Elasticsearch could not be searched: " + ex.getMessage(), ex);
        }
    }

    private static List<Long> ids(JsonNode response) {
        List<Long> ids = new ArrayList<>();
        if (response != null) {
            for (JsonNode hit : response.path("hits").path("hits")) {
                ids.add(hit.path("_id").asLong());
            }
        }
        return ids;
    }
}
