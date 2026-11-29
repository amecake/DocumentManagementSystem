package at.fhtw.swen3.paperless.genai.messaging;

/** Result of the summary for one document, consumed by the REST server. */
public record SummaryResultEvent(Long documentId, Status status, String summary, String error) {

    public enum Status {
        DONE,
        FAILED
    }

    public static SummaryResultEvent done(Long documentId, String summary) {
        return new SummaryResultEvent(documentId, Status.DONE, summary, null);
    }

    public static SummaryResultEvent failed(Long documentId, String error) {
        return new SummaryResultEvent(documentId, Status.FAILED, null, error);
    }
}
