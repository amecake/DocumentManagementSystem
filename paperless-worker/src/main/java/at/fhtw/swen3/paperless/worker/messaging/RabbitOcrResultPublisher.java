package at.fhtw.swen3.paperless.worker.messaging;

import at.fhtw.swen3.paperless.worker.config.RabbitConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class RabbitOcrResultPublisher implements OcrResultPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitOcrResultPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public RabbitOcrResultPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public void publish(OcrResultEvent event) {
        rabbitTemplate.convertAndSend(RabbitConfig.RESULT_EXCHANGE, "", event);
        log.info("Published OCR result for document {} (status={}) to exchange '{}'",
                event.documentId(), event.status(), RabbitConfig.RESULT_EXCHANGE);
    }
}
