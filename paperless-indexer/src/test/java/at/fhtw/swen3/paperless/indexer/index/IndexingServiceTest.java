package at.fhtw.swen3.paperless.indexer.index;

import at.fhtw.swen3.paperless.indexer.messaging.OcrResultEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class IndexingServiceTest {

    @Mock
    private DocumentIndex documentIndex;

    private IndexingService service;

    @BeforeEach
    void setUp() {
        service = new IndexingService(documentIndex);
    }

    @Test
    void handle_doneResult_indexesTheText() {
        service.handle(OcrResultEvent.done(1L, "Hello World"));

        verify(documentIndex).index(1L, "Hello World");
    }

    @Test
    void handle_failedResult_indexesNothing() {
        service.handle(OcrResultEvent.failed(1L, "Tesseract failed"));

        verifyNoInteractions(documentIndex);
    }

    @Test
    void handle_resultWithoutText_indexesNothing() {
        service.handle(OcrResultEvent.done(1L, "   "));
        service.handle(OcrResultEvent.done(2L, null));

        verifyNoInteractions(documentIndex);
    }

    @Test
    void handle_indexFails_passesTheExceptionOnSoThatTheMessageIsRetried() {
        doThrow(new IndexingException("Elasticsearch is down", null)).when(documentIndex).index(1L, "Hello World");

        assertThatThrownBy(() -> service.handle(OcrResultEvent.done(1L, "Hello World")))
                .isInstanceOf(IndexingException.class);
    }
}
