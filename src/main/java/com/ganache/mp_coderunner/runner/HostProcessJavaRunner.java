package com.ganache.mp_coderunner.runner;

import com.ganache.mp_coderunner.dto.ExecutionResult;
import com.ganache.mp_coderunner.dto.SubmissionRequest;
import com.ganache.mp_coderunner.util.StreamGobbler;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.*;

@Component
public class HostProcessJavaRunner implements LanguageRunner {

    private static final int DEFAULT_TIMEOUT_SECONDS = 5;
    private static final int COMPILE_TIMEOUT_SECONDS = 20;
    private static final int MAX_CAPTURE_BYTES = 200 * 1024; // 200 KB

    private final ExecutorService worker = new ThreadPoolExecutor(
            2,
            Math.max(2, Runtime.getRuntime().availableProcessors()),
            60, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(20),
            new ThreadPoolExecutor.AbortPolicy()
    );

    @Override
    public ExecutionResult run(SubmissionRequest req, String userId, String username) {
        Callable<ExecutionResult> task = () -> runInternal(req, userId, username);
        Future<ExecutionResult> f;
        try {
            f = worker.submit(task);
        } catch (RejectedExecutionException ex) {
            ExecutionResult r = ExecutionResult.internalError("Server busy - too many concurrent runs");
            r.setMessage("Rejected execution: " + ex.getMessage());
            return r;
        }

        int clientTimeout = (req.getTimeoutSeconds() != null) ? req.getTimeoutSeconds() : DEFAULT_TIMEOUT_SECONDS;
        int guard = clientTimeout + COMPILE_TIMEOUT_SECONDS + 5;
        try {
            return f.get(guard, TimeUnit.SECONDS);
        } catch (TimeoutException te) {
            f.cancel(true);
            ExecutionResult r = ExecutionResult.internalError("Execution timed out (guard)");
            r.setMessage("Guard timeout reached");
            return r;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ExecutionResult.internalError("Interrupted");
        } catch (ExecutionException e) {
            return ExecutionResult.internalError("Execution failed: " + e.getCause().getMessage());
        }
    }

    private ExecutionResult runInternal(SubmissionRequest req, String userId, String username) {
        ExecutionResult result = new ExecutionResult();
        result.setStartedAt(Instant.now());

        Path workDir = null;
        try {
            workDir = Files.createTempDirectory("run-" + UUID.randomUUID());
            Path src = workDir.resolve("Main.java");
            Files.writeString(src, req.getSource(), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);

            // compile
            ProcessBuilder compilePb = new ProcessBuilder("javac", "Main.java");
            compilePb.directory(workDir.toFile());
            compilePb.redirectErrorStream(false);

            Process compileProc = compilePb.start();
            StreamGobbler compileOutG = new StreamGobbler(compileProc.getInputStream(), MAX_CAPTURE_BYTES);
            StreamGobbler compileErrG = new StreamGobbler(compileProc.getErrorStream(), MAX_CAPTURE_BYTES);
            ExecutorService s = Executors.newFixedThreadPool(2);
            Future<String> co = s.submit(compileOutG);
            Future<String> ce = s.submit(compileErrG);

            boolean compiled = compileProc.waitFor(COMPILE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!compiled) {
                compileProc.destroyForcibly();
                s.shutdownNow();
                result.setStatus(ExecutionResult.Status.COMPILE_ERROR);
                result.setCompileOutput("Compilation timed out");
                result.setStdout("");
                result.setStderr("");
                result.setExitCode(-1);
                result.setFinishedAt(Instant.now());
                return result;
            }

            int cExit = compileProc.exitValue();
            String compileStdout = safeGet(co);
            String compileStderr = safeGet(ce);
            s.shutdown();

            result.setCompileOutput((compileStdout == null ? "" : compileStdout) + (compileStderr == null ? "" : ("\nERR:\n" + compileStderr)));
            if (cExit != 0) {
                result.setStatus(ExecutionResult.Status.COMPILE_ERROR);
                result.setStdout("");
                result.setStderr(compileStderr);
                result.setExitCode(cExit);
                result.setFinishedAt(Instant.now());
                return result;
            }

            // run
            ProcessBuilder runPb = new ProcessBuilder("java", "-classpath", ".", "Main");
            runPb.directory(workDir.toFile());
            runPb.redirectErrorStream(false);
            Process runProc = runPb.start();

            StreamGobbler runOutG = new StreamGobbler(runProc.getInputStream(), MAX_CAPTURE_BYTES);
            StreamGobbler runErrG = new StreamGobbler(runProc.getErrorStream(), MAX_CAPTURE_BYTES);

            ExecutorService s2 = Executors.newFixedThreadPool(2);
            Future<String> ro = s2.submit(runOutG);
            Future<String> re = s2.submit(runErrG);

            int runTimeout = (req.getTimeoutSeconds() != null) ? req.getTimeoutSeconds() : DEFAULT_TIMEOUT_SECONDS;
            boolean finished = runProc.waitFor(runTimeout, TimeUnit.SECONDS);
            if (!finished) {
                runProc.destroyForcibly();
                s2.shutdownNow();
                result.setStatus(ExecutionResult.Status.TIMEOUT);
                result.setStdout(safeGet(ro));
                result.setStderr(safeGet(re));
                result.setExitCode(-1);
                result.setFinishedAt(Instant.now());
                return result;
            }

            int runExit = runProc.exitValue();
            result.setStdout(safeGet(ro));
            result.setStderr(safeGet(re));
            result.setExitCode(runExit);
            result.setStatus(runExit == 0 ? ExecutionResult.Status.SUCCESS : ExecutionResult.Status.RUNTIME_ERROR);
            result.setFinishedAt(Instant.now());
            return result;

        } catch (IOException | InterruptedException e) {
            Thread.currentThread().interrupt();
            return ExecutionResult.internalError("Internal error: " + e.getMessage());
        } finally {
            if (workDir != null) {
                try {
                    deleteRecursively(workDir);
                } catch (IOException ignored) {}
            }
        }
    }

    private String safeGet(Future<String> f) {
        try {
            return f.get(200, TimeUnit.MILLISECONDS);
        } catch (Exception ignored) {
            return "";
        }
    }

    private void deleteRecursively(Path path) throws IOException {
        if (!Files.exists(path)) return;
        Files.walk(path)
                .sorted(java.util.Comparator.reverseOrder())
                .map(Path::toFile)
                .forEach(File::delete);
    }
}
