package com.ganache.mp_coderunner.runner;

import com.ganache.mp_coderunner.dto.ExecutionResult;
import com.ganache.mp_coderunner.dto.SubmissionRequest;

public interface LanguageRunner {
    /**
     * Compile and run submission. Implementations must fill ExecutionResult.
     * userId/username are metadata only (for logs/tracing).
     */
    ExecutionResult run(SubmissionRequest req, String userId, String username);
}
