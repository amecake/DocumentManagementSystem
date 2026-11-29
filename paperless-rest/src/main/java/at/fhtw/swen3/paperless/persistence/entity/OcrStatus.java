package at.fhtw.swen3.paperless.persistence.entity;

/**
 * State of the OCR job of a document. PENDING: the message was sent to the queue.
 * DONE: the OCR worker found the text (set when its result arrives).
 * FAILED: the message could not be sent (RabbitMQ not reachable) or the OCR itself failed.
 */
public enum OcrStatus {
    PENDING,
    DONE,
    FAILED
}
