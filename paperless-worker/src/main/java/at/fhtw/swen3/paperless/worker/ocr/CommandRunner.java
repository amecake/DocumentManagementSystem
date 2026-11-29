package at.fhtw.swen3.paperless.worker.ocr;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

/** Runs an external program (Ghostscript, Tesseract); an interface so that tests need neither of them. */
public interface CommandRunner {

    CommandResult run(List<String> command, Duration timeout) throws IOException;

    record CommandResult(int exitCode, String stdout, String stderr) {
        public boolean successful() {
            return exitCode == 0;
        }
    }
}
