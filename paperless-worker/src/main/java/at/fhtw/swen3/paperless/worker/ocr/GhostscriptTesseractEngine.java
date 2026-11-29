package at.fhtw.swen3.paperless.worker.ocr;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Ghostscript renders every PDF page to a PNG image, Tesseract reads the text of each image. */
@Component
public class GhostscriptTesseractEngine implements OcrEngine {

    private static final Logger log = LoggerFactory.getLogger(GhostscriptTesseractEngine.class);
    private static final String OUTPUT_FILE_ARG = "-sOutputFile=";

    private final CommandRunner runner;
    private final String languages;
    private final int dpi;
    private final Duration timeout;

    public GhostscriptTesseractEngine(CommandRunner runner,
                                      @Value("${ocr.languages:eng+deu}") String languages,
                                      @Value("${ocr.dpi:300}") int dpi,
                                      @Value("${ocr.timeout-seconds:120}") long timeoutSeconds) {
        this.runner = runner;
        this.languages = languages;
        this.dpi = dpi;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
    }

    @Override
    public String extractText(Path pdf) {
        Path pagesDirectory = null;
        try {
            pagesDirectory = Files.createTempDirectory("ocr-pages-");
            List<Path> pages = renderPages(pdf, pagesDirectory);

            List<String> texts = new ArrayList<>();
            for (Path page : pages) {
                String text = recognize(page).strip();
                if (!text.isEmpty()) {
                    texts.add(text);
                }
            }
            log.info("OCR finished: {} page(s), {} with text", pages.size(), texts.size());
            return String.join(System.lineSeparator() + System.lineSeparator(), texts);
        } catch (IOException ex) {
            throw new OcrException("OCR failed: " + ex.getMessage(), ex);
        } finally {
            TempFiles.deleteRecursively(pagesDirectory);
        }
    }

    private List<Path> renderPages(Path pdf, Path directory) throws IOException {
        List<String> command = List.of("gs", "-q", "-dBATCH", "-dNOPAUSE", "-dSAFER", "-sDEVICE=png16m",
                "-r" + dpi, OUTPUT_FILE_ARG + directory.resolve("page-%04d.png"), pdf.toString());
        CommandRunner.CommandResult result = runner.run(command, timeout);
        if (!result.successful()) {
            throw new OcrException("Ghostscript failed (exit code " + result.exitCode() + "): " + result.stderr().strip());
        }

        try (Stream<Path> files = Files.list(directory)) {
            List<Path> pages = files
                    .filter(file -> file.getFileName().toString().endsWith(".png"))
                    .sorted()
                    .toList();
            if (pages.isEmpty()) {
                throw new OcrException("Ghostscript produced no pages, is the file a valid PDF?");
            }
            return pages;
        }
    }

    private String recognize(Path page) throws IOException {
        List<String> command = List.of("tesseract", page.toString(), "stdout", "-l", languages);
        CommandRunner.CommandResult result = runner.run(command, timeout);
        if (!result.successful()) {
            throw new OcrException("Tesseract failed (exit code " + result.exitCode() + "): " + result.stderr().strip());
        }
        return result.stdout();
    }
}
