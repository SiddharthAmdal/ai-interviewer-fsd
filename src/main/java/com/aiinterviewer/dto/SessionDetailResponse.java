package com.aiinterviewer.dto;

import java.util.List;

public class SessionDetailResponse {
    private Long sessionId;
    private String role;
    private String difficulty;
    private String topic;
    private Double totalScore;
    private List<QuestionAnswerDto> questionAnswers;

    public SessionDetailResponse(Long sessionId, String role, String difficulty, String topic, Double totalScore,
                                 List<QuestionAnswerDto> questionAnswers) {
        this.sessionId = sessionId;
        this.role = role;
        this.difficulty = difficulty;
        this.topic = topic;
        this.totalScore = totalScore;
        this.questionAnswers = questionAnswers;
    }

    public Long getSessionId() {
        return sessionId;
    }

    public String getRole() {
        return role;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public String getTopic() {
        return topic;
    }

    public Double getTotalScore() {
        return totalScore;
    }

    public List<QuestionAnswerDto> getQuestionAnswers() {
        return questionAnswers;
    }

    public static class QuestionAnswerDto {
        private Long questionId;
        private String question;
        private String answer;
        private Double score;
        private String feedback;

        public QuestionAnswerDto(Long questionId, String question, String answer, Double score, String feedback) {
            this.questionId = questionId;
            this.question = question;
            this.answer = answer;
            this.score = score;
            this.feedback = feedback;
        }

        public Long getQuestionId() {
            return questionId;
        }

        public String getQuestion() {
            return question;
        }

        public String getAnswer() {
            return answer;
        }

        public Double getScore() {
            return score;
        }

        public String getFeedback() {
            return feedback;
        }
    }
}
