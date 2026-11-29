package at.fhtw.swen3.paperless.genai.messaging;

import at.fhtw.swen3.paperless.genai.config.RabbitConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class RabbitSummaryResultPublisher implements SummaryResultPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitSummaryResultPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public RabbitSummaryResultPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public void publish(SummaryResultEvent event) {
        // default exchange: the queue name is the routing key
        rabbitTemplate.convertAndSend(RabbitConfig.SUMMARY_RESULT_QUEUE, event);
        log.info("Published summary result for document {} (status={}) to queue '{}'",
                event.documentId(), event.status(), RabbitConfig.SUMMARY_RESULT_QUEUE);
    }
}
