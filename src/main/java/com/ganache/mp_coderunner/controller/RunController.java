package com.ganache.mp_coderunner.controller;

import com.ganache.mp_coderunner.dto.ExecutionResult;
import com.ganache.mp_coderunner.dto.SubmissionRequest;
import com.ganache.mp_coderunner.runner.LanguageRunner;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class RunController {

    private final LanguageRunner runner;

    public RunController(LanguageRunner runner) {
        this.runner = runner;
    }

    @PostMapping("/run")
    public ResponseEntity<ExecutionResult> run(@RequestBody SubmissionRequest req,
                                               @RequestHeader(value = "X-User-Id", required = false) String userId,
                                               @RequestHeader(value = "X-Username", required = false) String username) {
        if (req == null || req.getSource() == null || req.getSource().isBlank()) {
            return ResponseEntity.badRequest().body(ExecutionResult.internalError("No source provided"));
        }
        ExecutionResult res = runner.run(req, userId, username);
        return ResponseEntity.ok(res);
    }

    @GetMapping("/health")
    public String health() {
        return "OK";
    }


}
