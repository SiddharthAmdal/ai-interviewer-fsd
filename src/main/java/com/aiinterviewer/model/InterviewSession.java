package com.aiinterviewer.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "interview_sessions")
public class InterviewSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String role;

    @Column(nullable = false)
    private String difficulty = "Medium";

    @Column(nullable = false)
    private String topic = "General";

    @Column(name = "role_mode")
    private String roleMode;

    @Column(name = "target_level")
    private String targetLevel;

    @Column(name = "interviewer_tone")
    private String interviewerTone;

    @Column(name = "interviewer_persona")
    private String interviewerPersona;

    @Column(name = "question_count")
    private Integer questionCount;

    @Column(name = "current_question_index")
    private Integer currentQuestionIndex = 0;

    @Column(name = "completed")
    private Boolean completed = false;

    @Column(name = "analysis_focus", columnDefinition = "TEXT")
    private String analysisFocus;

    @Column(name = "resume_text", columnDefinition = "LONGTEXT")
    private String resumeText;

    @Column(name = "job_description_text", columnDefinition = "LONGTEXT")
    private String jobDescriptionText;

    @Column(name = "detected_skills", columnDefinition = "TEXT")
    private String detectedSkills;

    @Column(name = "benchmark_percentile")
    private Integer benchmarkPercentile;

    @Column(name = "benchmark_band")
    private String benchmarkBand;

    @Column(name = "hiring_decision")
    private String hiringDecision;

    @Column(name = "hiring_rationale", columnDefinition = "LONGTEXT")
    private String hiringRationale;

    @Column(name = "hiring_evidence", columnDefinition = "LONGTEXT")
    private String hiringEvidence;

    @Column(name = "debrief_report", columnDefinition = "LONGTEXT")
    private String debriefReport;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "total_score")
    private Double totalScore = 0.0;

    @OneToMany(mappedBy = "session")
    @OrderBy("questionOrder asc, id asc")
    private List<Question> questions = new ArrayList<>();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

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

    public String getRoleMode() {
        return roleMode;
    }

    public void setRoleMode(String roleMode) {
        this.roleMode = roleMode;
    }

    public String getTargetLevel() {
        return targetLevel;
    }

    public void setTargetLevel(String targetLevel) {
        this.targetLevel = targetLevel;
    }

    public String getInterviewerTone() {
        return interviewerTone;
    }

    public void setInterviewerTone(String interviewerTone) {
        this.interviewerTone = interviewerTone;
    }

    public String getInterviewerPersona() {
        return interviewerPersona;
    }

    public void setInterviewerPersona(String interviewerPersona) {
        this.interviewerPersona = interviewerPersona;
    }

    public Integer getQuestionCount() {
        return questionCount;
    }

    public void setQuestionCount(Integer questionCount) {
        this.questionCount = questionCount;
    }

    public Integer getCurrentQuestionIndex() {
        return currentQuestionIndex;
    }

    public void setCurrentQuestionIndex(Integer currentQuestionIndex) {
        this.currentQuestionIndex = currentQuestionIndex;
    }

    public Boolean getCompleted() {
        return completed;
    }

    public void setCompleted(Boolean completed) {
        this.completed = completed;
    }

    public String getAnalysisFocus() {
        return analysisFocus;
    }

    public void setAnalysisFocus(String analysisFocus) {
        this.analysisFocus = analysisFocus;
    }

    public String getResumeText() {
        return resumeText;
    }

    public void setResumeText(String resumeText) {
        this.resumeText = resumeText;
    }

    public String getJobDescriptionText() {
        return jobDescriptionText;
    }

    public void setJobDescriptionText(String jobDescriptionText) {
        this.jobDescriptionText = jobDescriptionText;
    }

    public String getDetectedSkills() {
        return detectedSkills;
    }

    public void setDetectedSkills(String detectedSkills) {
        this.detectedSkills = detectedSkills;
    }

    public Integer getBenchmarkPercentile() {
        return benchmarkPercentile;
    }

    public void setBenchmarkPercentile(Integer benchmarkPercentile) {
        this.benchmarkPercentile = benchmarkPercentile;
    }

    public String getBenchmarkBand() {
        return benchmarkBand;
    }

    public void setBenchmarkBand(String benchmarkBand) {
        this.benchmarkBand = benchmarkBand;
    }

    public String getHiringDecision() {
        return hiringDecision;
    }

    public void setHiringDecision(String hiringDecision) {
        this.hiringDecision = hiringDecision;
    }

    public String getHiringRationale() {
        return hiringRationale;
    }

    public void setHiringRationale(String hiringRationale) {
        this.hiringRationale = hiringRationale;
    }

    public String getHiringEvidence() {
        return hiringEvidence;
    }

    public void setHiringEvidence(String hiringEvidence) {
        this.hiringEvidence = hiringEvidence;
    }

    public String getDebriefReport() {
        return debriefReport;
    }

    public void setDebriefReport(String debriefReport) {
        this.debriefReport = debriefReport;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public Double getTotalScore() {
        return totalScore;
    }

    public void setTotalScore(Double totalScore) {
        this.totalScore = totalScore;
    }

    public List<Question> getQuestions() {
        return questions;
    }

    public void setQuestions(List<Question> questions) {
        this.questions = questions;
    }
}
