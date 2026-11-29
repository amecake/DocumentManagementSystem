package at.fhtw.swen3.paperless.messaging;

import at.fhtw.swen3.paperless.service.DocumentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** Receives the OCR results and hands them to the service layer. */
@Component
public class OcrResultListener {

    private static final Logger log = LoggerFactory.getLogger(OcrResultListener.class);

    private final DocumentService documentService;

    public OcrResultListener(DocumentService documentService) {
        this.documentService = documentService;
    }

    @RabbitListener(queues = RabbitConfig.STATUS_QUEUE)
    public void handleOcrResult(OcrResultEvent result) {
        log.info("Received OCR result for document {} (status={})", result.documentId(), result.status());
        documentService.applyOcrResult(result);
    }
}
