package at.fhtw.swen3.paperless.genai.messaging;

public interface SummaryResultPublisher {

    void publish(SummaryResultEvent event);
}
