package at.fhtw.swen3.paperless.genai.messaging;

import at.fhtw.swen3.paperless.genai.summary.SummaryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OcrResultListenerTest {

    @Mock
    private SummaryService summaryService;

    @Mock
    private SummaryResultPublisher publisher;

    @Test
    void handleOcrResult_publishesTheSummary() {
        var ocr = OcrResultEvent.done(1L, "Hello World");
        var summary = SummaryResultEvent.done(1L, "A greeting.");
        when(summaryService.process(ocr)).thenReturn(Optional.of(summary));

        new OcrResultListener(summaryService, publisher).handleOcrResult(ocr);

        verify(publisher).publish(summary);
    }

    @Test
    void handleOcrResult_nothingToSummarize_publishesNothing() {
        var ocr = OcrResultEvent.failed(1L, "Tesseract failed");
        when(summaryService.process(ocr)).thenReturn(Optional.empty());

        new OcrResultListener(summaryService, publisher).handleOcrResult(ocr);

        verifyNoInteractions(publisher);
    }
}
