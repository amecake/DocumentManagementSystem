package at.fhtw.swen3.paperless.genai.summary;

public interface Summarizer {

    /**
     * Summarizes the text.
     *
     * @throws GenAiException if there is no summary (no API key, API error, blocked answer)
     */
    String summarize(String text);
}
