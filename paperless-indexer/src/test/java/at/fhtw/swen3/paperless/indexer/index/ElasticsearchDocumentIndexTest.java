package at.fhtw.swen3.paperless.indexer.index;

import at.fhtw.swen3.paperless.indexer.index.FakeElasticsearch.Reply;
import at.fhtw.swen3.paperless.indexer.index.FakeElasticsearch.Request;
import co.elastic.clients.elasticsearch.ElasticsearchClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ElasticsearchDocumentIndexTest {

    private static final String ACKNOWLEDGED = """
            {"acknowledged":true,"shards_acknowledged":true,"index":"documents"}""";

    private static final String INDEXED = """
            {"_index":"documents","_id":"7","_version":1,"result":"created","_shards":{"total":1,"successful":1,"failed":0},"_seq_no":0,"_primary_term":1}""";

    private static final String ALREADY_EXISTS = """
            {"error":{"root_cause":[{"type":"resource_already_exists_exception","reason":"index [documents] already exists"}],"type":"resource_already_exists_exception","reason":"index [documents] already exists"},"status":400}""";

    private static final String BAD_MAPPING = """
            {"error":{"root_cause":[{"type":"mapper_parsing_exception","reason":"bad mapping"}],"type":"mapper_parsing_exception","reason":"bad mapping"},"status":400}""";

    private static final String SERVER_ERROR = """
            {"error":{"root_cause":[{"type":"exception","reason":"boom"}],"type":"exception","reason":"boom"},"status":500}""";

    private static final ObjectMapper JSON = new ObjectMapper();

    private FakeElasticsearch elasticsearch;
    private ElasticsearchClient client;
    private ElasticsearchDocumentIndex index;

    @BeforeEach
    void setUp() throws IOException {
        elasticsearch = new FakeElasticsearch();
        client = ElasticsearchClient.of(builder -> builder.host(elasticsearch.url()));
        index = new ElasticsearchDocumentIndex(client, "documents");
    }

    @AfterEach
    void tearDown() throws IOException {
        client.close();
        elasticsearch.close();
    }

    /** HEAD /documents answers with indexExistsStatus, creating the index and writing document 7 with the given replies. */
    private void respond(int indexExistsStatus, Reply createIndexReply, Reply writeDocumentReply) {
        elasticsearch.respondWith(request -> switch (request.line()) {
            case "HEAD /documents" -> new Reply(indexExistsStatus, "");
            case "PUT /documents" -> createIndexReply;
            case "PUT /documents/_doc/7" -> writeDocumentReply;
            default -> new Reply(500, SERVER_ERROR);
        });
    }

    private List<String> sentRequests() {
        return elasticsearch.requests().stream().map(Request::line).toList();
    }

    @Test
    void index_missingIndex_isCreatedWithTheMappingBeforeTheDocumentIsWritten() throws IOException {
        respond(404, new Reply(200, ACKNOWLEDGED), new Reply(201, INDEXED));

        index.index(7L, "Hello World");

        assertThat(sentRequests()).containsExactly("HEAD /documents", "PUT /documents", "PUT /documents/_doc/7");
        JsonNode mappings = JSON.readTree(elasticsearch.requests().get(1).body());
        assertThat(mappings.at("/mappings/properties/id/type").asText()).isEqualTo("keyword");
        assertThat(mappings.at("/mappings/properties/content/type").asText()).isEqualTo("text");
    }

    @Test
    void index_writesTheTextUnderTheIdOfTheDocumentAndWaitsUntilItIsSearchable() throws IOException {
        respond(200, new Reply(200, ACKNOWLEDGED), new Reply(201, INDEXED));

        index.index(7L, "Hello World");

        Request write = elasticsearch.requests().get(1);
        assertThat(write.line()).isEqualTo("PUT /documents/_doc/7");
        assertThat(write.query()).contains("refresh=wait_for");
        JsonNode document = JSON.readTree(write.body());
        assertThat(document.path("id").asLong()).isEqualTo(7L);
        assertThat(document.path("content").asText()).isEqualTo("Hello World");
    }

    @Test
    void index_existingIndex_isNotCreatedAgain() {
        respond(200, new Reply(200, ACKNOWLEDGED), new Reply(201, INDEXED));

        index.index(7L, "Hello World");

        assertThat(sentRequests()).containsExactly("HEAD /documents", "PUT /documents/_doc/7");
    }

    @Test
    void index_secondDocument_doesNotCheckTheIndexAgain() {
        respond(200, new Reply(200, ACKNOWLEDGED), new Reply(201, INDEXED));

        index.index(7L, "Hello World");
        index.index(7L, "Hello World");

        assertThat(sentRequests()).containsExactly("HEAD /documents", "PUT /documents/_doc/7", "PUT /documents/_doc/7");
    }

    @Test
    void index_indexCreatedByAnotherInstanceInTheMeantime_isNotAnError() {
        respond(404, new Reply(400, ALREADY_EXISTS), new Reply(201, INDEXED));

        assertThatCode(() -> index.index(7L, "Hello World")).doesNotThrowAnyException();

        assertThat(sentRequests()).endsWith("PUT /documents/_doc/7");
    }

    @Test
    void index_otherErrorWhileCreatingTheIndex_isAnIndexingError() {
        respond(404, new Reply(400, BAD_MAPPING), new Reply(201, INDEXED));

        assertThatThrownBy(() -> index.index(7L, "Hello World"))
                .isInstanceOf(IndexingException.class)
                .hasMessageContaining("Document 7");
    }

    @Test
    void index_elasticsearchFailsWhileWriting_throwsIndexingException() {
        respond(200, new Reply(200, ACKNOWLEDGED), new Reply(500, SERVER_ERROR));

        assertThatThrownBy(() -> index.index(7L, "Hello World"))
                .isInstanceOf(IndexingException.class)
                .hasMessageContaining("Document 7");
    }

    @Test
    void index_elasticsearchNotReachable_throwsIndexingException() throws IOException {
        String offlineUrl = elasticsearch.url();
        elasticsearch.close();

        try (ElasticsearchClient offline = ElasticsearchClient.of(builder -> builder.host(offlineUrl))) {
            ElasticsearchDocumentIndex offlineIndex = new ElasticsearchDocumentIndex(offline, "documents");

            assertThatThrownBy(() -> offlineIndex.index(7L, "Hello World"))
                    .isInstanceOf(IndexingException.class);
        }
    }
}
