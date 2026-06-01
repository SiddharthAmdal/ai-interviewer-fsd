package com.aiinterviewer.dto;

public class QuestionResponse {

    private Long questionId;
    private String question;
    private int questionNumber;
    private boolean completed;

    public QuestionResponse(Long questionId, String question, int questionNumber, boolean completed) {
        this.questionId = questionId;
        this.question = question;
        this.questionNumber = questionNumber;
        this.completed = completed;
    }

    public Long getQuestionId() {
        return questionId;
    }

    public String getQuestion() {
        return question;
    }

    public int getQuestionNumber() {
        return questionNumber;
    }

    public boolean isCompleted() {
        return completed;
    }
}
