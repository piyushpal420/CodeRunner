package com.ganache.mp_coderunner.dto;

public class SubmissionRequest {
    private String source;
    private Integer timeoutSeconds;

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public Integer getTimeoutSeconds() { return timeoutSeconds; }
    public void setTimeoutSeconds(Integer timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }
}

