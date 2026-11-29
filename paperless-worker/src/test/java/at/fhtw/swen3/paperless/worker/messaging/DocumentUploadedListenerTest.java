package at.fhtw.swen3.paperless.worker.messaging;

import at.fhtw.swen3.paperless.worker.ocr.OcrService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentUploadedListenerTest {

    @Mock
    private OcrService ocrService;

    @Mock
    private OcrResultPublisher resultPublisher;

    @Test
    void handleUpload_runsTheOcrAndPublishesTheResult() {
        var event = new DocumentUploadedEvent(1L, "Invoice", "invoice.pdf", "key-1");
        var result = OcrResultEvent.done(1L, "Hello World");
        when(ocrService.process(event)).thenReturn(result);

        new DocumentUploadedListener(ocrService, resultPublisher).handleUpload(event);

        verify(resultPublisher).publish(result);
    }

    @Test
    void handleUpload_publishesAlsoAFailedResult() {
        var event = new DocumentUploadedEvent(2L, "Broken", "broken.pdf", "key-2");
        var result = OcrResultEvent.failed(2L, "Ghostscript failed");
        when(ocrService.process(event)).thenReturn(result);

        new DocumentUploadedListener(ocrService, resultPublisher).handleUpload(event);

        verify(resultPublisher).publish(result);
    }
}
