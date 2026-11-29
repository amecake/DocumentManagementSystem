package at.fhtw.swen3.paperless.worker.ocr;

import java.nio.file.Path;

public interface OcrEngine {

    /**
     * Reads the text of all pages of the PDF.
     *
     * @throws OcrException if the text could not be extracted
     */
    String extractText(Path pdf);
}
