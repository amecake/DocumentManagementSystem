package at.fhtw.swen3.paperless.worker.messaging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RabbitOcrResultPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Test
    void publish_sendsTheResultToTheResultExchange() {
        var event = OcrResultEvent.done(1L, "Hello World");

        new RabbitOcrResultPublisher(rabbitTemplate).publish(event);

        verify(rabbitTemplate).convertAndSend("paperless.ocr.result", "", event);
    }
}
