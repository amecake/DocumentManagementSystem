package at.fhtw.swen3.paperless.exception;

/** The search index could not be reached or answered with an error. */
public class SearchUnavailableException extends RuntimeException {
    public SearchUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
