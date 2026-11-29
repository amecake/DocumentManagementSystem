package at.fhtw.swen3.paperless.worker.ocr;

import at.fhtw.swen3.paperless.worker.messaging.DocumentUploadedEvent;
import at.fhtw.swen3.paperless.worker.messaging.OcrResultEvent;
import at.fhtw.swen3.paperless.worker.storage.DocumentStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Loads the PDF from the file storage and runs the OCR; always answers with a result, also when it fails. */
@Service
public class OcrService {

    private static final Logger log = LoggerFactory.getLogger(OcrService.class);

    private final DocumentStorage storage;
    private final OcrEngine engine;

    public OcrService(DocumentStorage storage, OcrEngine engine) {
        this.storage = storage;
        this.engine = engine;
    }

    public OcrResultEvent process(DocumentUploadedEvent event) {
        if (!StringUtils.hasText(event.storageKey())) {
            log.warn("Document {} has no storage key, nothing to OCR", event.documentId());
            return OcrResultEvent.failed(event.documentId(), "Document has no stored file");
        }

        Path workDirectory = null;
        try {
            workDirectory = Files.createTempDirectory("ocr-");
            Path pdf = workDirectory.resolve("document.pdf");
            storage.download(event.storageKey(), pdf);
            String text = engine.extractText(pdf);
            log.info("OCR of document {} done: {} characters", event.documentId(), text.length());
            return OcrResultEvent.done(event.documentId(), text);
        } catch (IOException | RuntimeException ex) {
            log.error("OCR of document {} failed", event.documentId(), ex);
            return OcrResultEvent.failed(event.documentId(), describe(ex));
        } finally {
            TempFiles.deleteRecursively(workDirectory);
        }
    }

    private static String describe(Exception ex) {
        return ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
    }
}
