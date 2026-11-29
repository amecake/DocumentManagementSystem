package at.fhtw.swen3.paperless.indexer.messaging;

import at.fhtw.swen3.paperless.indexer.config.RabbitConfig;
import at.fhtw.swen3.paperless.indexer.index.IndexingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class OcrResultListener {

    private static final Logger log = LoggerFactory.getLogger(OcrResultListener.class);

    private final IndexingService indexingService;

    public OcrResultListener(IndexingService indexingService) {
        this.indexingService = indexingService;
    }

    @RabbitListener(queues = RabbitConfig.INDEX_QUEUE)
    public void handleOcrResult(OcrResultEvent result) {
        log.info("Indexing worker received OCR result for document {} (status={})", result.documentId(), result.status());
        indexingService.handle(result);
    }
}
