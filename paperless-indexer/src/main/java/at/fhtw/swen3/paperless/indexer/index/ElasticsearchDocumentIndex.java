package at.fhtw.swen3.paperless.indexer.index;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import co.elastic.clients.elasticsearch._types.Refresh;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class ElasticsearchDocumentIndex implements DocumentIndex {

    private static final Logger log = LoggerFactory.getLogger(ElasticsearchDocumentIndex.class);

    private final ElasticsearchClient client;
    private final String index;
    private volatile boolean indexReady;

    public ElasticsearchDocumentIndex(ElasticsearchClient client,
                                      @Value("${elasticsearch.index:documents}") String index) {
        this.client = client;
        this.index = index;
    }

    /** The document that is stored in Elasticsearch: the id of the document and its OCR text. */
    public record IndexedDocument(Long id, String content) {
    }

    @Override
    public void index(Long documentId, String text) {
        try {
            ensureIndex();
            // the application id is the Elasticsearch id: indexing a document again replaces the old entry;
            // wait_for: the document is searchable when the call returns
            client.index(request -> request
                    .index(index)
                    .id(String.valueOf(documentId))
                    .document(new IndexedDocument(documentId, text))
                    .refresh(Refresh.WaitFor));
            log.info("Document {} indexed in '{}' ({} characters)", documentId, index, text.length());
        } catch (IOException | RuntimeException ex) {
            throw new IndexingException("Document " + documentId + " could not be indexed: " + ex.getMessage(), ex);
        }
    }

    private void ensureIndex() throws IOException {
        if (indexReady) {
            return;
        }
        if (!client.indices().exists(request -> request.index(index)).value()) {
            createIndex();
        }
        indexReady = true;
    }

    private void createIndex() throws IOException {
        try {
            client.indices().create(request -> request
                    .index(index)
                    .mappings(mappings -> mappings
                            .properties("id", property -> property.keyword(keyword -> keyword))
                            .properties("content", property -> property.text(text -> text))));
            log.info("Created Elasticsearch index '{}'", index);
        } catch (ElasticsearchException ex) {
            // another instance created it in the meantime
            if (ex.error() == null || !"resource_already_exists_exception".equals(ex.error().type())) {
                throw ex;
            }
        }
    }
}
