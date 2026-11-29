package at.fhtw.swen3.paperless.messaging;

import at.fhtw.swen3.paperless.service.DocumentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SummaryResultListenerTest {

    @Mock
    private DocumentService documentService;

    @Test
    void handleSummaryResult_passesTheResultToTheService() {
        var result = SummaryResultEvent.done(1L, "A greeting.");

        new SummaryResultListener(documentService).handleSummaryResult(result);

        verify(documentService).applySummaryResult(result);
    }

    @Test
    void handleSummaryResult_passesAFailedResultToTheService() {
        var result = SummaryResultEvent.failed(2L, "Gemini answered with status 503");

        new SummaryResultListener(documentService).handleSummaryResult(result);

        verify(documentService).applySummaryResult(result);
    }
}
