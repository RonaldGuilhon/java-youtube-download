package com.ytdown.infrastructure.process;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Executa um comando externo e captura stdout/stderr.
 */
public final class CommandRunner {

    private CommandRunner() {
    }

    public static final class Result {
        private final int exitCode;
        private final String stdout;
        private final String stderr;

        public Result(int exitCode, String stdout, String stderr) {
            this.exitCode = exitCode;
            this.stdout = stdout;
            this.stderr = stderr;
        }

        public boolean isSuccess() {
            return exitCode == 0;
        }

        public String combined() {
            StringBuilder text = new StringBuilder(stdout == null ? "" : stdout);
            if (stderr != null && !stderr.trim().isEmpty()) {
                if (text.length() > 0) {
                    text.append(System.lineSeparator());
                }
                text.append(stderr);
            }
            return text.toString().trim();
        }

        public int exitCode() { return exitCode; }
        public String stdout() { return stdout; }
        public String stderr() { return stderr; }
    }

    public static Result run(List<String> command, Duration timeout) throws IOException, InterruptedException {
        Process process = new ProcessBuilder(command).start();

        ByteArrayOutputStream stdoutBuffer = new ByteArrayOutputStream();
        ByteArrayOutputStream stderrBuffer = new ByteArrayOutputStream();

        Thread stdoutThread = drain(process.getInputStream(), stdoutBuffer);
        Thread stderrThread = drain(process.getErrorStream(), stderrBuffer);
        stdoutThread.start();
        stderrThread.start();

        boolean finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
        if (!finished) {
            process.destroyForcibly();
            stdoutThread.join();
            stderrThread.join();
            return new Result(-1, toString(stdoutBuffer), "Tempo limite excedido ao executar o comando.");
        }

        stdoutThread.join();
        stderrThread.join();
        return new Result(process.exitValue(), toString(stdoutBuffer), toString(stderrBuffer));
    }

    private static Thread drain(InputStream input, ByteArrayOutputStream output) {
        Thread thread = new Thread(() -> {
            byte[] buffer = new byte[8192];
            try (InputStream stream = input) {
                int read;
                while ((read = stream.read(buffer)) != -1) {
                    synchronized (output) {
                        output.write(buffer, 0, read);
                    }
                }
            } catch (IOException ignored) {
                // Se a captura falhar, o codigo de saida ainda sera reportado.
            }
        });
        thread.setDaemon(true);
        return thread;
    }

    private static String toString(ByteArrayOutputStream buffer) {
        synchronized (buffer) {
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
