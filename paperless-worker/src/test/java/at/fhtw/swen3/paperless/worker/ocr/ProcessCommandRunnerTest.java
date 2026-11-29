package at.fhtw.swen3.paperless.worker.ocr;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProcessCommandRunnerTest {

    // the JVM that runs the test is available on every machine
    private static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    private final ProcessCommandRunner runner = new ProcessCommandRunner();

    @Test
    void run_successfulCommand_returnsExitCodeAndOutput() throws IOException {
        CommandRunner.CommandResult result = runner.run(List.of(JAVA, "-version"), Duration.ofSeconds(30));

        assertThat(result.successful()).isTrue();
        assertThat(result.exitCode()).isZero();
        // java prints its version on stderr
        assertThat(result.stderr()).containsIgnoringCase("version");
    }

    @Test
    void run_failingCommand_isNotSuccessful() throws IOException {
        CommandRunner.CommandResult result = runner.run(List.of(JAVA, "--no-such-option"), Duration.ofSeconds(30));

        assertThat(result.successful()).isFalse();
        assertThat(result.exitCode()).isNotZero();
    }

    @Test
    void run_unknownProgram_throwsIOException() {
        assertThatThrownBy(() -> runner.run(List.of("no-such-program-for-the-test"), Duration.ofSeconds(5)))
                .isInstanceOf(IOException.class);
    }
}
