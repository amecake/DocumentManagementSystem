package at.fhtw.swen3.paperless.search;

import at.fhtw.swen3.paperless.exception.SearchUnavailableException;
import at.fhtw.swen3.paperless.search.FakeElasticsearch.Reply;
import at.fhtw.swen3.paperless.search.FakeElasticsearch.Request;
import co.elastic.clients.elasticsearch.ElasticsearchClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ElasticsearchDocumentSearchTest {

    private static final String TWO_HITS = """
            {"took":1,"timed_out":false,"_shards":{"total":1,"successful":1,"skipped":0,"failed":0},"hits":{"total":{"value":2,"relation":"eq"},"max_score":1.0,"hits":[{"_index":"documents","_id":"3","_score":1.0},{"_index":"documents","_id":"1","_score":0.5}]}}""";

    private static final String NO_HITS = """
            {"took":1,"timed_out":false,"_shards":{"total":1,"successful":1,"skipped":0,"failed":0},"hits":{"total":{"value":0,"relation":"eq"},"max_score":null,"hits":[]}}""";

    private static final String NO_SUCH_INDEX = """
            {"error":{"root_cause":[{"type":"index_not_found_exception","reason":"no such index [documents]"}],"type":"index_not_found_exception","reason":"no such index [documents]"},"status":404}""";

    private static final String SERVER_ERROR = """
            {"error":{"root_cause":[{"type":"exception","reason":"boom"}],"type":"exception","reason":"boom"},"status":500}""";

    private static final ObjectMapper JSON = new ObjectMapper();

    private FakeElasticsearch elasticsearch;
    private ElasticsearchClient client;
    private ElasticsearchDocumentSearch search;

    @BeforeEach
    void setUp() throws IOException {
        elasticsearch = new FakeElasticsearch();
        client = ElasticsearchClient.of(builder -> builder.host(elasticsearch.url()));
        search = new ElasticsearchDocumentSearch(client, "documents");
    }

    @AfterEach
    void tearDown() throws IOException {
        client.close();
        elasticsearch.close();
    }

    @Test
    void searchIds_asksForFuzzyAndPrefixMatchesAndKeepsTheOrderOfTheHits() throws IOException {
        elasticsearch.respondWith(request -> new Reply(200, TWO_HITS));

        assertThat(search.searchIds("Helo")).containsExactly(3L, 1L);

        Request sent = elasticsearch.requests().get(0);
        assertThat(sent.line()).isEqualTo("POST /documents/_search");
        JsonNode body = JSON.readTree(sent.body());
        assertThat(body.at("/query/bool/should/0/match/content/query").asText()).isEqualTo("Helo");
        assertThat(body.at("/query/bool/should/0/match/content/fuzziness").asText()).isEqualTo("AUTO");
        assertThat(body.at("/query/bool/should/1/match_bool_prefix/content/query").asText()).isEqualTo("Helo");
        assertThat(body.at("/query/bool/minimum_should_match").asText()).isEqualTo("1");
        assertThat(body.path("_source").asBoolean(true)).isFalse();
    }

    @Test
    void searchIds_noHits_returnsAnEmptyList() {
        elasticsearch.respondWith(request -> new Reply(200, NO_HITS));

        assertThat(search.searchIds("nothing")).isEmpty();
    }

    @Test
    void searchIds_indexDoesNotExistYet_returnsAnEmptyList() {
        elasticsearch.respondWith(request -> new Reply(404, NO_SUCH_INDEX));

        assertThat(search.searchIds("hello")).isEmpty();
    }

    @Test
    void searchIds_elasticsearchFails_throwsSearchUnavailable() {
        elasticsearch.respondWith(request -> new Reply(500, SERVER_ERROR));

        assertThatThrownBy(() -> search.searchIds("hello"))
                .isInstanceOf(SearchUnavailableException.class)
                .hasMessageContaining("Elasticsearch");
    }

    @Test
    void searchIds_elasticsearchNotReachable_throwsSearchUnavailable() throws IOException {
        String offlineUrl = elasticsearch.url();
        elasticsearch.close();

        try (ElasticsearchClient offline = ElasticsearchClient.of(builder -> builder.host(offlineUrl))) {
            ElasticsearchDocumentSearch offlineSearch = new ElasticsearchDocumentSearch(offline, "documents");

            assertThatThrownBy(() -> offlineSearch.searchIds("hello"))
                    .isInstanceOf(SearchUnavailableException.class);
        }
    }
}
