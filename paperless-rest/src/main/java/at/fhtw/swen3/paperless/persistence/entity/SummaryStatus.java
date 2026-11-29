package at.fhtw.swen3.paperless.persistence.entity;

/**
 * State of the GenAI summary of a document. PENDING: the OCR text was found, the summary is on its way.
 * DONE: the summary is stored. FAILED: the GenAI service did not deliver one (see the log of the GenAI worker).
 * Documents without OCR text have no status.
 */
public enum SummaryStatus {
    PENDING,
    DONE,
    FAILED
}
