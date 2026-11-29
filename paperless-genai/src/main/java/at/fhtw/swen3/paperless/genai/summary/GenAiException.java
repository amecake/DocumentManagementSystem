package at.fhtw.swen3.paperless.genai.summary;

/** The GenAI service could not be used or did not answer with a summary. */
public class GenAiException extends RuntimeException {

    public GenAiException(String message) {
        super(message);
    }

    public GenAiException(String message, Throwable cause) {
        super(message, cause);
    }
}
