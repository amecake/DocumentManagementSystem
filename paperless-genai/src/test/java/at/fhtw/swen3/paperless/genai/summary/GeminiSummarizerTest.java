package at.fhtw.swen3.paperless.genai.summary;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiSummarizerTest {

    private static final String URL = "https://gemini.test/v1beta/models/test-model:generateContent";

    private static final String ANSWER = """
            {"candidates":[{"content":{"parts":[{"text":"A short summary."}]}}]}""";

    private MockRestServiceServer server;

    private GeminiSummarizer summarizer(String apiKey) {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://gemini.test");
        server = MockRestServiceServer.bindTo(builder).build();
        // at most 20 characters of the text, 3 attempts, no waiting time
        return new GeminiSummarizer(builder.build(), apiKey, "test-model", 20, 3, 0);
    }

    @Test
    void summarize_sendsTheTextWithTheKeyAndReturnsTheSummary() {
        GeminiSummarizer summarizer = summarizer("secret-key");
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "secret-key"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(containsString("Hello World")))
                .andRespond(withSuccess(ANSWER, MediaType.APPLICATION_JSON));

        assertThat(summarizer.summarize("Hello World")).isEqualTo("A short summary.");
        server.verify();
    }

    @Test
    void summarize_longText_isCutToTheLimit() {
        GeminiSummarizer summarizer = summarizer("key");
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.contents[0].parts[0].text")
                        .value(allOf(containsString("q".repeat(20)), not(containsString("q".repeat(21))))))
                .andRespond(withSuccess(ANSWER, MediaType.APPLICATION_JSON));

        summarizer.summarize("q".repeat(100));

        server.verify();
    }

    @Test
    void summarize_joinsAllPartsOfTheAnswer() {
        GeminiSummarizer summarizer = summarizer("key");
        server.expect(requestTo(URL)).andRespond(withSuccess("""
                {"candidates":[{"content":{"parts":[{"text":"First "},{"text":"second."}]}}]}""",
                MediaType.APPLICATION_JSON));

        assertThat(summarizer.summarize("text")).isEqualTo("First second.");
    }

    @Test
    void summarize_serverError_isTriedAgain() {
        GeminiSummarizer summarizer = summarizer("key");
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(requestTo(URL)).andRespond(withSuccess(ANSWER, MediaType.APPLICATION_JSON));

        assertThat(summarizer.summarize("text")).isEqualTo("A short summary.");
        server.verify();
    }

    @Test
    void summarize_serverKeepsFailing_givesUpAfterTheMaximumNumberOfAttempts() {
        GeminiSummarizer summarizer = summarizer("key");
        server.expect(ExpectedCount.times(3), requestTo(URL))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> summarizer.summarize("text"))
                .isInstanceOf(GenAiException.class)
                .hasMessageContaining("503");
        server.verify();
    }

    @Test
    void summarize_clientError_isNotTriedAgain() {
        GeminiSummarizer summarizer = summarizer("key");
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"error":{"message":"API key not valid"}}"""));

        assertThatThrownBy(() -> summarizer.summarize("text"))
                .isInstanceOf(GenAiException.class)
                .hasMessageContaining("400")
                .hasMessageContaining("API key not valid");
        server.verify();
    }

    @Test
    void summarize_networkError_givesUpAfterTheMaximumNumberOfAttempts() {
        GeminiSummarizer summarizer = summarizer("key");
        server.expect(ExpectedCount.times(3), requestTo(URL)).andRespond(request -> {
            throw new IOException("Connection refused");
        });

        assertThatThrownBy(() -> summarizer.summarize("text"))
                .isInstanceOf(GenAiException.class)
                .hasMessageContaining("could not be reached");
        server.verify();
    }

    @Test
    void summarize_answerWithoutText_throwsGenAiExceptionWithTheReason() {
        GeminiSummarizer summarizer = summarizer("key");
        server.expect(requestTo(URL)).andRespond(withSuccess("""
                {"promptFeedback":{"blockReason":"SAFETY"}}""", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> summarizer.summarize("text"))
                .isInstanceOf(GenAiException.class)
                .hasMessageContaining("SAFETY");
    }

    @Test
    void summarize_withoutApiKey_failsWithoutCallingGemini() {
        GeminiSummarizer summarizer = summarizer("");

        assertThatThrownBy(() -> summarizer.summarize("text"))
                .isInstanceOf(GenAiException.class)
                .hasMessageContaining("GEMINI_API_KEY");
        server.verify();
    }
}
