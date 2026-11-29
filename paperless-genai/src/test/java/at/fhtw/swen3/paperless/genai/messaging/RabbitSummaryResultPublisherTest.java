package at.fhtw.swen3.paperless.genai.messaging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RabbitSummaryResultPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Test
    void publish_sendsTheResultToTheSummaryResultQueue() {
        var event = SummaryResultEvent.done(1L, "A greeting.");

        new RabbitSummaryResultPublisher(rabbitTemplate).publish(event);

        verify(rabbitTemplate).convertAndSend("paperless.summary.result", event);
    }
}
