package at.fhtw.swen3.paperless.indexer.messaging;

/** Result of the OCR for one document, sent by the OCR worker. */
public record OcrResultEvent(Long documentId, Status status, String text, String error) {

    public enum Status {
        DONE,
        FAILED
    }

    public static OcrResultEvent done(Long documentId, String text) {
        return new OcrResultEvent(documentId, Status.DONE, text, null);
    }

    public static OcrResultEvent failed(Long documentId, String error) {
        return new OcrResultEvent(documentId, Status.FAILED, null, error);
    }
}
