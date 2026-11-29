package at.fhtw.swen3.paperless.search;

import at.fhtw.swen3.paperless.exception.SearchUnavailableException;
import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;

/** Searches the OCR text in Elasticsearch: a fuzzy match (typos) or a prefix match ("Hel" finds "Hello"). */
@Component
public class ElasticsearchDocumentSearch implements DocumentSearch {

    private static final String CONTENT = "content";
    private static final int MAX_HITS = 100;

    private final ElasticsearchClient client;
    private final String index;

    public ElasticsearchDocumentSearch(ElasticsearchClient client,
                                       @Value("${elasticsearch.index:documents}") String index) {
        this.client = client;
        this.index = index;
    }

    @Override
    public List<Long> searchIds(String query) {
        try {
            SearchResponse<Void> response = client.search(search -> search
                            .index(index)
                            .size(MAX_HITS)
                            .source(source -> source.fetch(false))
                            .query(q -> q.bool(bool -> bool
                                    .should(should -> should.match(match -> match
                                            .field(CONTENT)
                                            .query(query)
                                            .fuzziness("AUTO")))
                                    .should(should -> should.matchBoolPrefix(prefix -> prefix
                                            .field(CONTENT)
                                            .query(query)))
                                    .minimumShouldMatch("1"))),
                    Void.class);
            return response.hits().hits().stream()
                    .map(Hit::id)
                    .map(Long::valueOf)
                    .toList();
        } catch (ElasticsearchException ex) {
            if (ex.status() == 404) {
                // the index is created with the first indexed document
                return List.of();
            }
            throw new SearchUnavailableException("Elasticsearch could not be searched: " + ex.getMessage(), ex);
        } catch (IOException | RuntimeException ex) {
            throw new SearchUnavailableException("Elasticsearch could not be searched: " + ex.getMessage(), ex);
        }
    }
}
