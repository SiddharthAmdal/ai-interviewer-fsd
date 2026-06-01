package com.aiinterviewer.dto;

import jakarta.validation.constraints.NotBlank;

public class InterviewSetupRequest {

    @NotBlank
    private String role;

    @NotBlank
    private String difficulty;

    @NotBlank
    private String topic;

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(String difficulty) {
        this.difficulty = difficulty;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }
}
