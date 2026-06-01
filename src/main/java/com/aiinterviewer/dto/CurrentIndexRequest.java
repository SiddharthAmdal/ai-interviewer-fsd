package com.aiinterviewer.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class CurrentIndexRequest {

    @NotNull
    @Min(0)
    private Integer currentQuestionIndex;

    public Integer getCurrentQuestionIndex() {
        return currentQuestionIndex;
    }

    public void setCurrentQuestionIndex(Integer currentQuestionIndex) {
        this.currentQuestionIndex = currentQuestionIndex;
    }
}
