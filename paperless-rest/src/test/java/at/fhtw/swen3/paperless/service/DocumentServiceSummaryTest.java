package at.fhtw.swen3.paperless.service;

import at.fhtw.swen3.paperless.messaging.DocumentEventPublisher;
import at.fhtw.swen3.paperless.messaging.OcrResultEvent;
import at.fhtw.swen3.paperless.messaging.SummaryResultEvent;
import at.fhtw.swen3.paperless.persistence.entity.DocumentEntity;
import at.fhtw.swen3.paperless.persistence.entity.OcrStatus;
import at.fhtw.swen3.paperless.persistence.entity.SummaryStatus;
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
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentServiceSummaryTest {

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

    private DocumentEntity existingDocument() {
        DocumentEntity document = new DocumentEntity();
        document.setId(1L);
        document.setTitle("Hello");
        document.setOriginalFilename("hello.pdf");
        document.setOcrStatus(OcrStatus.PENDING);
        when(documentRepository.findById(1L)).thenReturn(Optional.of(document));
        return document;
    }

    @Test
    void applySummaryResult_done_storesTheSummary() {
        DocumentEntity document = existingDocument();

        service.applySummaryResult(SummaryResultEvent.done(1L, "A greeting."));

        assertThat(document.getSummary()).isEqualTo("A greeting.");
        assertThat(document.getSummaryStatus()).isEqualTo(SummaryStatus.DONE);
    }

    @Test
    void applySummaryResult_failed_setsStatusFailedWithoutSummary() {
        DocumentEntity document = existingDocument();

        service.applySummaryResult(SummaryResultEvent.failed(1L, "Gemini answered with status 503"));

        assertThat(document.getSummary()).isNull();
        assertThat(document.getSummaryStatus()).isEqualTo(SummaryStatus.FAILED);
    }

    @Test
    void applySummaryResult_unknownDocument_isIgnored() {
        when(documentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatCode(() -> service.applySummaryResult(SummaryResultEvent.done(99L, "text")))
                .doesNotThrowAnyException();
    }

    @Test
    void applyOcrResult_doneWithText_marksTheSummaryAsPending() {
        DocumentEntity document = existingDocument();
        document.setSummary("old summary");

        service.applyOcrResult(OcrResultEvent.done(1L, "Hello World"));

        assertThat(document.getSummaryStatus()).isEqualTo(SummaryStatus.PENDING);
        assertThat(document.getSummary()).isNull();
    }

    @Test
    void applyOcrResult_doneWithoutText_expectsNoSummary() {
        DocumentEntity document = existingDocument();

        service.applyOcrResult(OcrResultEvent.done(1L, "  "));

        assertThat(document.getSummaryStatus()).isNull();
    }

    @Test
    void applyOcrResult_failed_expectsNoSummary() {
        DocumentEntity document = existingDocument();

        service.applyOcrResult(OcrResultEvent.failed(1L, "Tesseract failed"));

        assertThat(document.getSummaryStatus()).isNull();
    }
}
