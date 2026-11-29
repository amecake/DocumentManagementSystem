package at.fhtw.swen3.paperless.worker.messaging;

/** Sent by the REST server after an upload; storageKey is the object key of the PDF in MinIO. */
public record DocumentUploadedEvent(Long documentId, String title, String filename, String storageKey) {
}
