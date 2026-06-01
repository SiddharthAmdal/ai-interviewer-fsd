package com.aiinterviewer.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record InterviewSessionResponse(
        Long sessionId,
        String roleMode,
        String role,
        String targetLevel,
        String interviewerTone,
        String interviewerPersona,
        Integer questionCount,
        Integer currentQuestionIndex,
        Integer answeredCount,
        boolean completed,
        Double totalScore,
        Double averageScore,
        String analysisFocus,
        List<String> skills,
        Integer benchmarkPercentile,
        String benchmarkBand,
        String hiringDecision,
        String hiringRationale,
        List<String> hiringEvidence,
        String debriefReport,
        Map<String, Double> averageCompetencies,
        List<QuestionState> questions,
        LocalDateTime createdAt
) {
    public record QuestionState(
            Long questionId,
            Integer questionOrder,
            String source,
            String question,
            String answer,
            Double score,
            String strengths,
            String improvements,
            String referenceAnswer,
            String interviewerReply,
            Map<String, Integer> competencies
    ) {
    }
}
