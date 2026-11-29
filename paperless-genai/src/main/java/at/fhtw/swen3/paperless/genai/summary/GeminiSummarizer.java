package at.fhtw.swen3.paperless.genai.summary;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

/** Asks Google Gemini (generateContent REST API) for a summary. Rate limits and server errors are tried again. */
@Component
public class GeminiSummarizer implements Summarizer {

    private static final Logger log = LoggerFactory.getLogger(GeminiSummarizer.class);

    private static final String PROMPT = "Summarize the following document in at most five sentences. "
            + "Write the summary in the language of the document. Reply with the summary only.\n\nDocument:\n";

    private final RestClient client;
    private final String apiKey;
    private final String model;
    private final int maxChars;
    private final int maxAttempts;
    private final long retryDelayMs;

    public GeminiSummarizer(RestClient geminiRestClient,
                            @Value("${gemini.api-key:}") String apiKey,
                            @Value("${gemini.model}") String model,
                            @Value("${gemini.max-chars:100000}") int maxChars,
                            @Value("${gemini.max-attempts:3}") int maxAttempts,
                            @Value("${gemini.retry-delay-ms:2000}") long retryDelayMs) {
        this.client = geminiRestClient;
        this.apiKey = apiKey;
        this.model = model;
        this.maxChars = maxChars;
        this.maxAttempts = maxAttempts;
        this.retryDelayMs = retryDelayMs;
    }

    @Override
    public String summarize(String text) {
        if (!StringUtils.hasText(apiKey)) {
            throw new GenAiException("GEMINI_API_KEY is not set");
        }
        String content = text.length() > maxChars ? text.substring(0, maxChars) : text;
        Map<String, Object> body = Map.of("contents",
                List.of(Map.of("parts", List.of(Map.of("text", PROMPT + content)))));

        for (int attempt = 1; ; attempt++) {
            try {
                JsonNode response = client.post()
                        .uri("/v1beta/models/{model}:generateContent", model)
                        .header("x-goog-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body)
                        .retrieve()
                        .body(JsonNode.class);
                String summary = extractSummary(response);
                log.info("Gemini ({}) summarized {} characters into {} characters", model, content.length(), summary.length());
                return summary;
            } catch (HttpStatusCodeException ex) {
                if (!isRetryable(ex.getStatusCode()) || attempt >= maxAttempts) {
                    throw new GenAiException("Gemini answered with status " + ex.getStatusCode().value() + ": "
                            + shorten(ex.getResponseBodyAsString()), ex);
                }
                log.warn("Gemini answered with status {} (attempt {} of {}), trying again",
                        ex.getStatusCode().value(), attempt, maxAttempts);
            } catch (ResourceAccessException ex) {
                if (attempt >= maxAttempts) {
                    throw new GenAiException("Gemini could not be reached: " + ex.getMessage(), ex);
                }
                log.warn("Gemini could not be reached (attempt {} of {}): {}", attempt, maxAttempts, ex.getMessage());
            } catch (RestClientException ex) {
                throw new GenAiException("Gemini request failed: " + ex.getMessage(), ex);
            }
            pause(attempt);
        }
    }

    private static boolean isRetryable(HttpStatusCode status) {
        return status.value() == 429 || status.is5xxServerError();
    }

    private void pause(int attempt) {
        try {
            Thread.sleep(retryDelayMs * attempt);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new GenAiException("Interrupted while waiting for Gemini", ex);
        }
    }

    private static String extractSummary(JsonNode response) {
        if (response == null) {
            throw new GenAiException("Gemini returned an empty answer");
        }
        StringBuilder summary = new StringBuilder();
        for (JsonNode part : response.path("candidates").path(0).path("content").path("parts")) {
            summary.append(part.path("text").asText(""));
        }
        if (!StringUtils.hasText(summary)) {
            String reason = response.path("promptFeedback").path("blockReason")
                    .asText(response.path("candidates").path(0).path("finishReason").asText("unknown"));
            throw new GenAiException("Gemini returned no summary (" + reason + ")");
        }
        return summary.toString().strip();
    }

    private static String shorten(String text) {
        if (text == null) {
            return "";
        }
        return text.length() > 300 ? text.substring(0, 300) + "..." : text;
    }
}
