package at.fhtw.swen3.paperless.indexer.messaging;

import at.fhtw.swen3.paperless.indexer.index.IndexingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OcrResultListenerTest {

    @Mock
    private IndexingService indexingService;

    @Test
    void handleOcrResult_passesTheResultToTheIndexingService() {
        var result = OcrResultEvent.done(1L, "Hello World");

        new OcrResultListener(indexingService).handleOcrResult(result);

        verify(indexingService).handle(result);
    }
}
