package com.aiinterviewer.dto;

public class StartSessionResponse {

    private Long sessionId;

    public StartSessionResponse(Long sessionId) {
        this.sessionId = sessionId;
    }

    public Long getSessionId() {
        return sessionId;
    }
}
