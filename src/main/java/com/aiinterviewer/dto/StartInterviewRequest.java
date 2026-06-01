package com.aiinterviewer.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public class StartInterviewRequest {

    @NotBlank
    private String roleMode;

    @NotBlank
    private String selectedRole;

    private String analyzedRole;

    @NotBlank
    private String targetLevel;

    @NotBlank
    private String interviewerTone;

    @NotBlank
    private String interviewerPersona;

    @NotNull
    @Min(3)
    @Max(12)
    private Integer questionCount;

    @NotEmpty
    private List<String> skills;

    @NotBlank
    private String resumeText;

    private String jobDescriptionText;

    private String analysisFocus;

    public String getRoleMode() {
        return roleMode;
    }

    public void setRoleMode(String roleMode) {
        this.roleMode = roleMode;
    }

    public String getSelectedRole() {
        return selectedRole;
    }

    public void setSelectedRole(String selectedRole) {
        this.selectedRole = selectedRole;
    }

    public String getAnalyzedRole() {
        return analyzedRole;
    }

    public void setAnalyzedRole(String analyzedRole) {
        this.analyzedRole = analyzedRole;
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

    public List<String> getSkills() {
        return skills;
    }

    public void setSkills(List<String> skills) {
        this.skills = skills;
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

    public String getAnalysisFocus() {
        return analysisFocus;
    }

    public void setAnalysisFocus(String analysisFocus) {
        this.analysisFocus = analysisFocus;
    }
}
