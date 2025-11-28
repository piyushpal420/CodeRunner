package com.ganache.mp_coderunner.dto;

import java.time.Instant;

public class ExecutionResult {
    public enum Status { SUCCESS, COMPILE_ERROR, RUNTIME_ERROR, TIMEOUT, INTERNAL_ERROR }

    private Status status;
    private String compileOutput;
    private String stdout;
    private String stderr;
    private int exitCode;
    private Instant startedAt;
    private Instant finishedAt;
    private String message;

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getCompileOutput() { return compileOutput; }
    public void setCompileOutput(String compileOutput) { this.compileOutput = compileOutput; }
    public String getStdout() { return stdout; }
    public void setStdout(String stdout) { this.stdout = stdout; }
    public String getStderr() { return stderr; }
    public void setStderr(String stderr) { this.stderr = stderr; }
    public int getExitCode() { return exitCode; }
    public void setExitCode(int exitCode) { this.exitCode = exitCode; }
    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public void setFinishedAt(Instant finishedAt) { this.finishedAt = finishedAt; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public static ExecutionResult internalError(String message) {
        ExecutionResult r = new ExecutionResult();
        r.setStatus(Status.INTERNAL_ERROR);
        r.setMessage(message);
        r.setStartedAt(Instant.now());
        r.setFinishedAt(Instant.now());
        return r;
    }
}

