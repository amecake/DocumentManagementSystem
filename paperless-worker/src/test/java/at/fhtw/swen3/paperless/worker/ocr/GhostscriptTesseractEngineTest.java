package at.fhtw.swen3.paperless.worker.ocr;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GhostscriptTesseractEngineTest {

    private static final String SEPARATOR = System.lineSeparator() + System.lineSeparator();

    @TempDir
    Path tempDir;

    private final List<List<String>> commands = new ArrayList<>();
    private Path pagesDirectory;

    private Path pdf() {
        return tempDir.resolve("in.pdf");
    }

    private GhostscriptTesseractEngine engine(CommandRunner runner) {
        return new GhostscriptTesseractEngine(runner, "eng+deu", 300, 30);
    }

    /** Fake for Ghostscript (creates the page images) and Tesseract (answers with the image name). */
    private CommandRunner fakeRunner(int pages) {
        return (command, timeout) -> {
            commands.add(command);
            if ("gs".equals(command.get(0))) {
                String output = command.stream()
                        .filter(arg -> arg.startsWith("-sOutputFile="))
                        .findFirst()
                        .orElseThrow()
                        .substring("-sOutputFile=".length());
                pagesDirectory = Path.of(output).getParent();
                for (int i = 1; i <= pages; i++) {
                    Files.writeString(pagesDirectory.resolve(String.format("page-%04d.png", i)), "image");
                }
                return new CommandRunner.CommandResult(0, "", "");
            }
            String page = Path.of(command.get(1)).getFileName().toString();
            return new CommandRunner.CommandResult(0, "text of " + page + System.lineSeparator(), "");
        };
    }

    @Test
    void extractText_joinsThePagesInOrder() {
        String text = engine(fakeRunner(2)).extractText(pdf());

        assertThat(text).isEqualTo("text of page-0001.png" + SEPARATOR + "text of page-0002.png");
    }

    @Test
    void extractText_passesResolutionAndLanguageToTheTools() {
        engine(fakeRunner(1)).extractText(pdf());

        assertThat(commands.get(0)).contains("gs", "-dSAFER", "-r300", pdf().toString());
        assertThat(commands.get(1)).containsSubsequence("tesseract", "stdout", "-l", "eng+deu");
    }

    @Test
    void extractText_removesTheRenderedPagesAgain() {
        engine(fakeRunner(2)).extractText(pdf());

        assertThat(pagesDirectory).doesNotExist();
    }

    @Test
    void extractText_pagesWithoutText_areLeftOut() {
        CommandRunner runner = (command, timeout) -> {
            if ("gs".equals(command.get(0))) {
                return fakeRunner(2).run(command, timeout);
            }
            boolean firstPage = command.get(1).endsWith("page-0001.png");
            return new CommandRunner.CommandResult(0, firstPage ? "   " : "only second", "");
        };

        assertThat(engine(runner).extractText(pdf())).isEqualTo("only second");
    }

    @Test
    void extractText_ghostscriptFails_throwsOcrException() {
        CommandRunner runner = (command, timeout) -> new CommandRunner.CommandResult(1, "", "Error: /undefined");

        assertThatThrownBy(() -> engine(runner).extractText(pdf()))
                .isInstanceOf(OcrException.class)
                .hasMessageContaining("Ghostscript failed")
                .hasMessageContaining("/undefined");
    }

    @Test
    void extractText_ghostscriptCreatesNoPages_throwsOcrException() {
        CommandRunner runner = (command, timeout) -> new CommandRunner.CommandResult(0, "", "");

        assertThatThrownBy(() -> engine(runner).extractText(pdf()))
                .isInstanceOf(OcrException.class)
                .hasMessageContaining("no pages");
    }

    @Test
    void extractText_tesseractFails_throwsOcrException() {
        CommandRunner runner = (command, timeout) -> {
            if ("gs".equals(command.get(0))) {
                return fakeRunner(1).run(command, timeout);
            }
            return new CommandRunner.CommandResult(1, "", "Failed loading language 'deu'");
        };

        assertThatThrownBy(() -> engine(runner).extractText(pdf()))
                .isInstanceOf(OcrException.class)
                .hasMessageContaining("Tesseract failed")
                .hasMessageContaining("deu");
    }

    @Test
    void extractText_programCannotBeStarted_throwsOcrException() {
        CommandRunner runner = (command, timeout) -> {
            throw new IOException("Cannot run program \"gs\"");
        };

        assertThatThrownBy(() -> engine(runner).extractText(pdf()))
                .isInstanceOf(OcrException.class)
                .hasMessageContaining("Cannot run program");
    }
}
