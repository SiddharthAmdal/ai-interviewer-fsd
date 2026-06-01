package com.aiinterviewer.dto;

import java.util.List;

public record ProfileAnalysisResponse(
        String roleMode,
        String role,
        List<String> skills,
        String jdFocus,
        String resumeText,
        String jobDescriptionText
) {
}
