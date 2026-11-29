package at.fhtw.swen3.paperless.genai.summary;

import at.fhtw.swen3.paperless.genai.messaging.OcrResultEvent;
import at.fhtw.swen3.paperless.genai.messaging.SummaryResultEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Optional;

/** Creates the summary for a finished OCR; answers with a result also when the GenAI service fails. */
@Service
public class SummaryService {

    private static final Logger log = LoggerFactory.getLogger(SummaryService.class);

    private final Summarizer summarizer;

    public SummaryService(Summarizer summarizer) {
        this.summarizer = summarizer;
    }

    /** Empty if there is nothing to summarize (the OCR failed or found no text). */
    public Optional<SummaryResultEvent> process(OcrResultEvent ocrResult) {
        if (ocrResult.status() != OcrResultEvent.Status.DONE) {
            log.info("Document {}: the OCR failed, no summary", ocrResult.documentId());
            return Optional.empty();
        }
        if (!StringUtils.hasText(ocrResult.text())) {
            log.info("Document {}: the OCR found no text, no summary", ocrResult.documentId());
            return Optional.empty();
        }
        try {
            String summary = summarizer.summarize(ocrResult.text());
            return Optional.of(SummaryResultEvent.done(ocrResult.documentId(), summary));
        } catch (GenAiException ex) {
            log.error("Summary of document {} failed: {}", ocrResult.documentId(), ex.getMessage());
            return Optional.of(SummaryResultEvent.failed(ocrResult.documentId(), ex.getMessage()));
        }
    }
}
