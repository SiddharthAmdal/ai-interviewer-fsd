package com.aiinterviewer.dto;

public class EvaluationResult {
    private double score;
    private String strengths;
    private String weaknesses;
    private String idealAnswer;

    public EvaluationResult() {
    }

    public EvaluationResult(double score, String strengths, String weaknesses, String idealAnswer) {
        this.score = score;
        this.strengths = strengths;
        this.weaknesses = weaknesses;
        this.idealAnswer = idealAnswer;
    }

    public double getScore() {
        return score;
    }

    public void setScore(double score) {
        this.score = score;
    }

    public String getStrengths() {
        return strengths;
    }

    public void setStrengths(String strengths) {
        this.strengths = strengths;
    }

    public String getWeaknesses() {
        return weaknesses;
    }

    public void setWeaknesses(String weaknesses) {
        this.weaknesses = weaknesses;
    }

    public String getIdealAnswer() {
        return idealAnswer;
    }

    public void setIdealAnswer(String idealAnswer) {
        this.idealAnswer = idealAnswer;
    }
}
