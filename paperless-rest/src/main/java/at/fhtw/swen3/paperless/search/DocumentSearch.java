package at.fhtw.swen3.paperless.search;

import java.util.List;

public interface DocumentSearch {

    /**
     * Ids of the documents whose OCR text matches the query (fuzzy and prefix match), best match first.
     *
     * @throws at.fhtw.swen3.paperless.exception.SearchUnavailableException if the index cannot be asked
     */
    List<Long> searchIds(String query);
}
