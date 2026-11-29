package at.fhtw.swen3.paperless.worker.messaging;

public interface OcrResultPublisher {

    void publish(OcrResultEvent event);
}
