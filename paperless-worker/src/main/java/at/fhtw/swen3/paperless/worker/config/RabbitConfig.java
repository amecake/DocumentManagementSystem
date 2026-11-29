package at.fhtw.swen3.paperless.worker.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String OCR_QUEUE = "paperless.ocr";

    /** The OCR result goes to every consumer: the REST server (status, text) and the indexing worker. */
    public static final String RESULT_EXCHANGE = "paperless.ocr.result";
    public static final String STATUS_QUEUE = "paperless.status";
    public static final String INDEX_QUEUE = "paperless.index";

    // the REST server sends to this queue through the default exchange, so no exchange or binding is needed
    @Bean
    public Queue ocrQueue() {
        return QueueBuilder.durable(OCR_QUEUE).build();
    }

    // exchange, queues and bindings are declared by every participant (declaring is idempotent),
    // so that no result is lost when the worker is faster than a consumer
    @Bean
    public FanoutExchange ocrResultExchange() {
        return new FanoutExchange(RESULT_EXCHANGE, true, false);
    }

    @Bean
    public Queue statusQueue() {
        return QueueBuilder.durable(STATUS_QUEUE).build();
    }

    @Bean
    public Queue indexQueue() {
        return QueueBuilder.durable(INDEX_QUEUE).build();
    }

    @Bean
    public Binding statusBinding(Queue statusQueue, FanoutExchange ocrResultExchange) {
        return BindingBuilder.bind(statusQueue).to(ocrResultExchange);
    }

    @Bean
    public Binding indexBinding(Queue indexQueue, FanoutExchange ocrResultExchange) {
        return BindingBuilder.bind(indexQueue).to(ocrResultExchange);
    }

    @Bean
    public MessageConverter jacksonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
