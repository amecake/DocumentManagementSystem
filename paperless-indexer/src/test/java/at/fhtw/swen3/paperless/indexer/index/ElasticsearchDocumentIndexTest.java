package at.fhtw.swen3.paperless.indexer.index;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ElasticsearchDocumentIndexTest {

    private static final String INDEX_URL = "http://es.test/documents";
    private static final String DOCUMENT_URL = "http://es.test/documents/_doc/7?refresh=wait_for";

    private MockRestServiceServer server;
    private ElasticsearchDocumentIndex index;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://es.test");
        server = MockRestServiceServer.bindTo(builder).build();
        index = new ElasticsearchDocumentIndex(builder.build(), "documents");
    }

    private void expectDocumentToBeWritten() {
        server.expect(requestTo(DOCUMENT_URL))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.content").value("Hello World"))
                .andRespond(withStatus(HttpStatus.CREATED));
    }

    @Test
    void index_missingIndex_isCreatedWithTheMappingBeforeTheDocumentIsWritten() {
        server.expect(requestTo(INDEX_URL)).andExpect(method(HttpMethod.HEAD))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        server.expect(requestTo(INDEX_URL)).andExpect(method(HttpMethod.PUT))
                .andExpect(jsonPath("$.mappings.properties.content.type").value("text"))
                .andExpect(jsonPath("$.mappings.properties.id.type").value("keyword"))
                .andRespond(withSuccess());
        expectDocumentToBeWritten();

        index.index(7L, "Hello World");

        server.verify();
    }

    @Test
    void index_existingIndex_isNotCreatedAgain() {
        server.expect(requestTo(INDEX_URL)).andExpect(method(HttpMethod.HEAD)).andRespond(withSuccess());
        expectDocumentToBeWritten();

        index.index(7L, "Hello World");

        server.verify();
    }

    @Test
    void index_secondDocument_doesNotCheckTheIndexAgain() {
        server.expect(requestTo(INDEX_URL)).andExpect(method(HttpMethod.HEAD)).andRespond(withSuccess());
        expectDocumentToBeWritten();
        expectDocumentToBeWritten();

        index.index(7L, "Hello World");
        index.index(7L, "Hello World");

        server.verify();
    }

    @Test
    void index_indexCreatedByAnotherInstanceInTheMeantime_isNotAnError() {
        server.expect(requestTo(INDEX_URL)).andExpect(method(HttpMethod.HEAD))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        server.expect(requestTo(INDEX_URL)).andExpect(method(HttpMethod.PUT))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"error":{"type":"resource_already_exists_exception"},"status":400}"""));
        expectDocumentToBeWritten();

        assertThatCode(() -> index.index(7L, "Hello World")).doesNotThrowAnyException();
        server.verify();
    }

    @Test
    void index_otherBadRequestWhileCreatingTheIndex_isAnIndexingError() {
        server.expect(requestTo(INDEX_URL)).andExpect(method(HttpMethod.HEAD))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        server.expect(requestTo(INDEX_URL)).andExpect(method(HttpMethod.PUT))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"error":{"type":"mapper_parsing_exception"},"status":400}"""));

        assertThatThrownBy(() -> index.index(7L, "Hello World"))
                .isInstanceOf(IndexingException.class);
    }

    @Test
    void index_elasticsearchFails_throwsIndexingException() {
        server.expect(requestTo(INDEX_URL)).andExpect(method(HttpMethod.HEAD)).andRespond(withServerError());

        assertThatThrownBy(() -> index.index(7L, "Hello World"))
                .isInstanceOf(IndexingException.class)
                .hasMessageContaining("Document 7");
    }
}
