package at.fhtw.swen3.paperless.indexer.index;

public interface DocumentIndex {

    /**
     * Stores the text of the document in the search index; the document id is the id in the index,
     * so indexing the same document again replaces the old entry.
     *
     * @throws IndexingException if the index could not be written
     */
    void index(Long documentId, String text);
}
