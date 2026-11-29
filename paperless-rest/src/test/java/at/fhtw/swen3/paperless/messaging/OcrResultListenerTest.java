package at.fhtw.swen3.paperless.messaging;

import at.fhtw.swen3.paperless.service.DocumentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OcrResultListenerTest {

    @Mock
    private DocumentService documentService;

    @Test
    void handleOcrResult_passesTheResultToTheService() {
        var result = OcrResultEvent.done(1L, "Hello World");

        new OcrResultListener(documentService).handleOcrResult(result);

        verify(documentService).applyOcrResult(result);
    }

    @Test
    void handleOcrResult_passesAFailedResultToTheService() {
        var result = OcrResultEvent.failed(2L, "Ghostscript failed");

        new OcrResultListener(documentService).handleOcrResult(result);

        verify(documentService).applyOcrResult(result);
    }
}
