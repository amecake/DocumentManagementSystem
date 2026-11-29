package at.fhtw.swen3.paperless.indexer.index;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;

@Component
public class ElasticsearchDocumentIndex implements DocumentIndex {

    private static final Logger log = LoggerFactory.getLogger(ElasticsearchDocumentIndex.class);

    private static final String MAPPING = """
            {"mappings":{"properties":{"id":{"type":"keyword"},"content":{"type":"text"}}}}""";

    private final RestClient client;
    private final String index;
    private volatile boolean indexReady;

    public ElasticsearchDocumentIndex(RestClient elasticsearchRestClient,
                                      @Value("${elasticsearch.index:documents}") String index) {
        this.client = elasticsearchRestClient;
        this.index = index;
    }

    @Override
    public void index(Long documentId, String text) {
        try {
            ensureIndex();
            client.put()
                    .uri("/{index}/_doc/{id}?refresh=wait_for", index, documentId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("id", documentId, "content", text))
                    .retrieve()
                    .toBodilessEntity();
            log.info("Document {} indexed in '{}' ({} characters)", documentId, index, text.length());
        } catch (RestClientException ex) {
            throw new IndexingException("Document " + documentId + " could not be indexed: " + ex.getMessage(), ex);
        }
    }

    private void ensureIndex() {
        if (indexReady) {
            return;
        }
        try {
            client.head().uri("/{index}", index).retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.NotFound missing) {
            createIndex();
        }
        indexReady = true;
    }

    private void createIndex() {
        try {
            client.put()
                    .uri("/{index}", index)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(MAPPING)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Created Elasticsearch index '{}'", index);
        } catch (HttpClientErrorException.BadRequest ex) {
            // another instance created it in the meantime
            if (!ex.getResponseBodyAsString().contains("resource_already_exists_exception")) {
                throw ex;
            }
        }
    }
}
