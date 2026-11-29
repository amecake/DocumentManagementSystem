package at.fhtw.swen3.paperless.indexer.index;

import at.fhtw.swen3.paperless.indexer.messaging.OcrResultEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/** Writes the text of successful OCR results to the search index. */
@Service
public class IndexingService {

    private static final Logger log = LoggerFactory.getLogger(IndexingService.class);

    private final DocumentIndex documentIndex;

    public IndexingService(DocumentIndex documentIndex) {
        this.documentIndex = documentIndex;
    }

    public void handle(OcrResultEvent result) {
        if (result.status() != OcrResultEvent.Status.DONE) {
            log.info("Document {}: OCR failed, nothing to index", result.documentId());
            return;
        }
        if (!StringUtils.hasText(result.text())) {
            log.info("Document {}: the OCR found no text, nothing to index", result.documentId());
            return;
        }
        documentIndex.index(result.documentId(), result.text());
    }
}
