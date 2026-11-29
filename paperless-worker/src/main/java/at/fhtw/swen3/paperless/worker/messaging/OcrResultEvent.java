package at.fhtw.swen3.paperless.worker.messaging;

/** Result of the OCR for one document, consumed by the REST server and the indexing worker. */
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
