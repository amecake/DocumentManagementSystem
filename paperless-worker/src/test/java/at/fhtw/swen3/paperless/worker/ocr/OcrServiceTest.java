package at.fhtw.swen3.paperless.worker.ocr;

import at.fhtw.swen3.paperless.worker.messaging.DocumentUploadedEvent;
import at.fhtw.swen3.paperless.worker.messaging.OcrResultEvent;
import at.fhtw.swen3.paperless.worker.storage.DocumentStorage;
import at.fhtw.swen3.paperless.worker.storage.StorageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OcrServiceTest {

    private static final DocumentUploadedEvent EVENT = new DocumentUploadedEvent(1L, "Hello", "hello.pdf", "key-1");

    @Mock
    private DocumentStorage storage;

    @Mock
    private OcrEngine engine;

    private OcrService service;

    @BeforeEach
    void setUp() {
        service = new OcrService(storage, engine);
    }

    private void storageWritesThePdf() {
        doAnswer(invocation -> {
            Files.writeString(invocation.<Path>getArgument(1), "%PDF-1.4");
            return null;
        }).when(storage).download(eq("key-1"), any(Path.class));
    }

    @Test
    void process_downloadsThePdfAndReturnsTheText() {
        storageWritesThePdf();
        when(engine.extractText(any(Path.class))).thenReturn("Hello World");

        OcrResultEvent result = service.process(EVENT);

        assertThat(result.status()).isEqualTo(OcrResultEvent.Status.DONE);
        assertThat(result.documentId()).isEqualTo(1L);
        assertThat(result.text()).isEqualTo("Hello World");
        assertThat(result.error()).isNull();
    }

    @Test
    void process_removesTheTemporaryPdfAgain() {
        storageWritesThePdf();
        when(engine.extractText(any(Path.class))).thenReturn("Hello World");

        service.process(EVENT);

        ArgumentCaptor<Path> pdf = ArgumentCaptor.forClass(Path.class);
        verify(engine).extractText(pdf.capture());
        assertThat(pdf.getValue()).doesNotExist();
        assertThat(pdf.getValue().getParent()).doesNotExist();
    }

    @Test
    void process_storageFails_returnsFailedResultWithoutOcr() {
        doThrow(new StorageException("MinIO is down", null)).when(storage).download(any(), any(Path.class));

        OcrResultEvent result = service.process(EVENT);

        assertThat(result.status()).isEqualTo(OcrResultEvent.Status.FAILED);
        assertThat(result.error()).contains("MinIO is down");
        assertThat(result.text()).isNull();
        verifyNoInteractions(engine);
    }

    @Test
    void process_ocrFails_returnsFailedResult() {
        storageWritesThePdf();
        when(engine.extractText(any(Path.class))).thenThrow(new OcrException("Tesseract failed"));

        OcrResultEvent result = service.process(EVENT);

        assertThat(result.status()).isEqualTo(OcrResultEvent.Status.FAILED);
        assertThat(result.documentId()).isEqualTo(1L);
        assertThat(result.error()).isEqualTo("Tesseract failed");
    }

    @Test
    void process_exceptionWithoutMessage_usesTheExceptionName() {
        storageWritesThePdf();
        when(engine.extractText(any(Path.class))).thenThrow(new IllegalStateException());

        assertThat(service.process(EVENT).error()).isEqualTo("IllegalStateException");
    }

    @Test
    void process_withoutStorageKey_failsWithoutTouchingStorage() {
        var oldDocument = new DocumentUploadedEvent(2L, "Old", "old.pdf", null);

        OcrResultEvent result = service.process(oldDocument);

        assertThat(result.status()).isEqualTo(OcrResultEvent.Status.FAILED);
        assertThat(result.error()).isEqualTo("Document has no stored file");
        verifyNoInteractions(storage, engine);
    }
}
