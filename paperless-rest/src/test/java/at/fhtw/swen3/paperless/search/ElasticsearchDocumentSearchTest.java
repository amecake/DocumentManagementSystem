package at.fhtw.swen3.paperless.search;

import at.fhtw.swen3.paperless.exception.SearchUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ElasticsearchDocumentSearchTest {

    private MockRestServiceServer server;
    private ElasticsearchDocumentSearch search;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://es.test");
        server = MockRestServiceServer.bindTo(builder).build();
        search = new ElasticsearchDocumentSearch(builder.build(), "documents");
    }

    @Test
    void searchIds_asksForFuzzyAndPrefixMatchesAndKeepsTheOrderOfTheHits() {
        server.expect(requestTo("http://es.test/documents/_search"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.query.bool.should[0].match.content.query").value("Helo"))
                .andExpect(jsonPath("$.query.bool.should[0].match.content.fuzziness").value("AUTO"))
                .andExpect(jsonPath("$.query.bool.should[1].match_bool_prefix.content").value("Helo"))
                .andExpect(jsonPath("$.query.bool.minimum_should_match").value(1))
                .andRespond(withSuccess("""
                        {"hits":{"hits":[{"_id":"3"},{"_id":"1"}]}}""", MediaType.APPLICATION_JSON));

        assertThat(search.searchIds("Helo")).containsExactly(3L, 1L);
        server.verify();
    }

    @Test
    void searchIds_noHits_returnsAnEmptyList() {
        server.expect(requestTo("http://es.test/documents/_search"))
                .andRespond(withSuccess("""
                        {"hits":{"hits":[]}}""", MediaType.APPLICATION_JSON));

        assertThat(search.searchIds("nothing")).isEmpty();
    }

    @Test
    void searchIds_indexDoesNotExistYet_returnsAnEmptyList() {
        server.expect(requestTo("http://es.test/documents/_search"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"error":{"type":"index_not_found_exception"},"status":404}"""));

        assertThat(search.searchIds("hello")).isEmpty();
    }

    @Test
    void searchIds_elasticsearchFails_throwsSearchUnavailable() {
        server.expect(requestTo("http://es.test/documents/_search")).andRespond(withServerError());

        assertThatThrownBy(() -> search.searchIds("hello"))
                .isInstanceOf(SearchUnavailableException.class)
                .hasMessageContaining("Elasticsearch");
    }

    @Test
    void searchIds_connectionRefused_throwsSearchUnavailable() {
        server.expect(requestTo("http://es.test/documents/_search"))
                .andRespond(request -> {
                    throw new IOException("Connection refused");
                });

        assertThatThrownBy(() -> search.searchIds("hello"))
                .isInstanceOf(SearchUnavailableException.class);
    }
}
