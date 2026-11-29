package at.fhtw.swen3.paperless.messaging;

import at.fhtw.swen3.paperless.service.DocumentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** Receives the summaries of the GenAI worker and hands them to the service layer. */
@Component
public class SummaryResultListener {

    private static final Logger log = LoggerFactory.getLogger(SummaryResultListener.class);

    private final DocumentService documentService;

    public SummaryResultListener(DocumentService documentService) {
        this.documentService = documentService;
    }

    @RabbitListener(queues = RabbitConfig.SUMMARY_RESULT_QUEUE)
    public void handleSummaryResult(SummaryResultEvent result) {
        log.info("Received summary result for document {} (status={})", result.documentId(), result.status());
        documentService.applySummaryResult(result);
    }
}
