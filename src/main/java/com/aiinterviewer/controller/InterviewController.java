package com.aiinterviewer.controller;

import com.aiinterviewer.dto.AnswerSubmissionRequest;
import com.aiinterviewer.dto.CurrentIndexRequest;
import com.aiinterviewer.dto.InterviewSessionResponse;
import com.aiinterviewer.dto.ProfileAnalysisResponse;
import com.aiinterviewer.dto.StartInterviewRequest;
import com.aiinterviewer.service.DocumentParsingService;
import com.aiinterviewer.service.InterviewService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/interview")
public class InterviewController {

    private final InterviewService interviewService;
    private final DocumentParsingService documentParsingService;

    public InterviewController(InterviewService interviewService, DocumentParsingService documentParsingService) {
        this.interviewService = interviewService;
        this.documentParsingService = documentParsingService;
    }

    @PostMapping(value = "/profile/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProfileAnalysisResponse> analyzeProfile(
            @RequestParam String roleMode,
            @RequestParam(required = false) String selectedRole,
            @RequestParam("resumeFile") MultipartFile resumeFile,
            @RequestParam(required = false) MultipartFile jobDescriptionFile,
            @RequestParam(required = false) String jobDescriptionText
    ) {
        String resumeText = documentParsingService.extractText(resumeFile);
        String jdText = jobDescriptionFile != null && !jobDescriptionFile.isEmpty()
                ? documentParsingService.extractText(jobDescriptionFile)
                : (jobDescriptionText == null ? "" : jobDescriptionText.trim());

        return ResponseEntity.ok(interviewService.analyzeProfile(roleMode, selectedRole, resumeText, jdText));
    }

    @PostMapping("/sessions/start")
    public ResponseEntity<InterviewSessionResponse> startSession(Authentication authentication,
                                                                @Valid @RequestBody StartInterviewRequest request) {
        return ResponseEntity.ok(interviewService.startSession(authentication.getName(), request));
    }

    @GetMapping("/sessions/{sessionId}")
    public ResponseEntity<InterviewSessionResponse> getSession(Authentication authentication,
                                                               @PathVariable Long sessionId) {
        return ResponseEntity.ok(interviewService.getSession(authentication.getName(), sessionId));
    }

    @PostMapping("/sessions/{sessionId}/current-index")
    public ResponseEntity<InterviewSessionResponse> updateCurrentIndex(Authentication authentication,
                                                                       @PathVariable Long sessionId,
                                                                       @Valid @RequestBody CurrentIndexRequest request) {
        return ResponseEntity.ok(interviewService.updateCurrentIndex(
                authentication.getName(),
                sessionId,
                request.getCurrentQuestionIndex()
        ));
    }

    @PostMapping("/sessions/{sessionId}/stop")
    public ResponseEntity<InterviewSessionResponse> stopSession(Authentication authentication,
                                                                @PathVariable Long sessionId) {
        return ResponseEntity.ok(interviewService.stopSession(authentication.getName(), sessionId));
    }

    @GetMapping(value = "/sessions/{sessionId}/report", produces = "text/markdown")
    public ResponseEntity<String> report(Authentication authentication, @PathVariable Long sessionId) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=interview_debrief_" + sessionId + ".md")
                .body(interviewService.loadReport(authentication.getName(), sessionId));
    }

    @PostMapping("/questions/{questionId}/answer")
    public ResponseEntity<InterviewSessionResponse> submitAnswer(Authentication authentication,
                                                                 @PathVariable Long questionId,
                                                                 @Valid @RequestBody AnswerSubmissionRequest request) {
        return ResponseEntity.ok(interviewService.submitAnswer(
                authentication.getName(),
                questionId,
                request.getAnswerText()
        ));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBusinessError(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleStateError(IllegalStateException ex) {
        return ResponseEntity.internalServerError().body(Map.of("error", ex.getMessage()));
    }
}
