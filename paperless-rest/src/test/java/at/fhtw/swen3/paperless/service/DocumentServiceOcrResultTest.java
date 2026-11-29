package at.fhtw.swen3.paperless.service;

import at.fhtw.swen3.paperless.messaging.DocumentEventPublisher;
import at.fhtw.swen3.paperless.messaging.OcrResultEvent;
import at.fhtw.swen3.paperless.persistence.entity.DocumentEntity;
import at.fhtw.swen3.paperless.persistence.entity.OcrStatus;
import at.fhtw.swen3.paperless.persistence.repository.DocumentRepository;
import at.fhtw.swen3.paperless.persistence.repository.TagRepository;
import at.fhtw.swen3.paperless.search.DocumentSearch;
import at.fhtw.swen3.paperless.service.mapper.DocumentMapper;
import at.fhtw.swen3.paperless.storage.FileStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentServiceOcrResultTest {

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private TagRepository tagRepository;

    @Mock
    private DocumentEventPublisher eventPublisher;

    @Mock
    private FileStorage fileStorage;

    @Mock
    private DocumentSearch documentSearch;

    private DocumentService service;

    @BeforeEach
    void setUp() {
        service = new DocumentServiceImpl(documentRepository, Mappers.getMapper(DocumentMapper.class), tagRepository,
                eventPublisher, fileStorage, documentSearch);
    }

    private static DocumentEntity pendingDocument() {
        DocumentEntity document = new DocumentEntity();
        document.setId(1L);
        document.setTitle("Hello");
        document.setOriginalFilename("hello.pdf");
        document.setOcrStatus(OcrStatus.PENDING);
        return document;
    }

    @Test
    void applyOcrResult_done_storesTextAndSetsStatusDone() {
        DocumentEntity document = pendingDocument();
        when(documentRepository.findById(1L)).thenReturn(Optional.of(document));

        service.applyOcrResult(OcrResultEvent.done(1L, "Hello World"));

        assertThat(document.getOcrStatus()).isEqualTo(OcrStatus.DONE);
        assertThat(document.getOcrText()).isEqualTo("Hello World");
    }

    @Test
    void applyOcrResult_doneWithoutText_isStillDone() {
        DocumentEntity document = pendingDocument();
        when(documentRepository.findById(1L)).thenReturn(Optional.of(document));

        service.applyOcrResult(OcrResultEvent.done(1L, null));

        assertThat(document.getOcrStatus()).isEqualTo(OcrStatus.DONE);
        assertThat(document.getOcrText()).isNull();
    }

    @Test
    void applyOcrResult_failed_setsStatusFailedAndKeepsNoText() {
        DocumentEntity document = pendingDocument();
        when(documentRepository.findById(1L)).thenReturn(Optional.of(document));

        service.applyOcrResult(OcrResultEvent.failed(1L, "Tesseract failed"));

        assertThat(document.getOcrStatus()).isEqualTo(OcrStatus.FAILED);
        assertThat(document.getOcrText()).isNull();
    }

    @Test
    void applyOcrResult_unknownDocument_isIgnored() {
        when(documentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatCode(() -> service.applyOcrResult(OcrResultEvent.done(99L, "text")))
                .doesNotThrowAnyException();

        verify(documentRepository, never()).save(any());
    }
}
