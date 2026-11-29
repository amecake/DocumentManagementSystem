package at.fhtw.swen3.paperless.genai.messaging;

import at.fhtw.swen3.paperless.genai.config.RabbitConfig;
import at.fhtw.swen3.paperless.genai.summary.SummaryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class OcrResultListener {

    private static final Logger log = LoggerFactory.getLogger(OcrResultListener.class);

    private final SummaryService summaryService;
    private final SummaryResultPublisher publisher;

    public OcrResultListener(SummaryService summaryService, SummaryResultPublisher publisher) {
        this.summaryService = summaryService;
        this.publisher = publisher;
    }

    @RabbitListener(queues = RabbitConfig.SUMMARY_QUEUE)
    public void handleOcrResult(OcrResultEvent result) {
        log.info("GenAI worker received OCR result for document {} (status={})", result.documentId(), result.status());
        summaryService.process(result).ifPresent(publisher::publish);
    }
}
