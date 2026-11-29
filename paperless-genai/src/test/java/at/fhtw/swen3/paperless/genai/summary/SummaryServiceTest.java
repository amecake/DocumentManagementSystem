package at.fhtw.swen3.paperless.genai.summary;

import at.fhtw.swen3.paperless.genai.messaging.OcrResultEvent;
import at.fhtw.swen3.paperless.genai.messaging.SummaryResultEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SummaryServiceTest {

    @Mock
    private Summarizer summarizer;

    private SummaryService service;

    @BeforeEach
    void setUp() {
        service = new SummaryService(summarizer);
    }

    @Test
    void process_doneResultWithText_returnsTheSummary() {
        when(summarizer.summarize("Hello World")).thenReturn("A greeting.");

        Optional<SummaryResultEvent> result = service.process(OcrResultEvent.done(1L, "Hello World"));

        assertThat(result).contains(SummaryResultEvent.done(1L, "A greeting."));
    }

    @Test
    void process_genAiFails_returnsAFailedResult() {
        when(summarizer.summarize("Hello World")).thenThrow(new GenAiException("Gemini answered with status 503"));

        Optional<SummaryResultEvent> result = service.process(OcrResultEvent.done(1L, "Hello World"));

        assertThat(result).isPresent();
        assertThat(result.get().status()).isEqualTo(SummaryResultEvent.Status.FAILED);
        assertThat(result.get().documentId()).isEqualTo(1L);
        assertThat(result.get().error()).contains("503");
        assertThat(result.get().summary()).isNull();
    }

    @Test
    void process_failedOcr_hasNothingToSummarize() {
        assertThat(service.process(OcrResultEvent.failed(1L, "Tesseract failed"))).isEmpty();
        verifyNoInteractions(summarizer);
    }

    @Test
    void process_ocrWithoutText_hasNothingToSummarize() {
        assertThat(service.process(OcrResultEvent.done(1L, "  "))).isEmpty();
        assertThat(service.process(OcrResultEvent.done(2L, null))).isEmpty();
        verifyNoInteractions(summarizer);
    }
}
