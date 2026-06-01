package com.aiinterviewer.controller;

import com.aiinterviewer.dto.InterviewSessionResponse;
import com.aiinterviewer.service.InterviewService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final InterviewService interviewService;

    public DashboardController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @GetMapping("/sessions")
    public ResponseEntity<List<InterviewSessionResponse>> sessions(Authentication authentication) {
        return ResponseEntity.ok(interviewService.dashboard(authentication.getName()));
    }
}
