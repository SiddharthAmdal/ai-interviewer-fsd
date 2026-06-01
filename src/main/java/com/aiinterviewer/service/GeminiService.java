package com.aiinterviewer.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
public class GeminiService {

    @Value("${puter.auth.token:eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJ0IjoiZ3VpIiwidiI6IjAuMC4wIiwidSI6Ing2RlppMjlHVHBPUVR3TjFoUmZGYmc9PSIsInV1IjoibmZOZ2JhMVpTcXlvNlUyd3MxYi94UT09IiwiaWF0IjoxNzczMDA0MDMwfQ.xiPbgc7JLVjce9to7XtPbVaCEGryKh8ZQ1dAIoHaM5g}")
    private String puterAuthToken;

    @Value("${puter.model:google/gemini-2.5-flash-lite}")
    private String puterModel;

    private final ObjectMapper objectMapper = new ObjectMapper();

    public boolean isConfigured() {
        return puterAuthToken != null && !puterAuthToken.isBlank();
    }

    public String generateText(String systemPrompt, String userPrompt) {
        return callPuterBridge(systemPrompt, userPrompt);
    }

    public JsonNode generateJson(String systemPrompt, String userPrompt) {
        String raw = callPuterBridge(systemPrompt, userPrompt);
        return parseJson(raw);
    }

    private String callPuterBridge(String systemPrompt, String userPrompt) {
        if (!isConfigured()) {
            throw new IllegalStateException("PUTER_AUTH_TOKEN is not configured");
        }

        try {
            Map<String, Object> payload = Map.of(
                    "system_prompt", systemPrompt == null ? "" : systemPrompt,
                    "user_prompt", userPrompt == null ? "" : userPrompt,
                    "model", puterModel,
                    "max_new_tokens", 1024
            );
            String inputJson = objectMapper.writeValueAsString(payload);

            // Path to the script relative to project root or absolute
            String scriptPath = "src/main/resources/scripts/puter_bridge.js";
            
            ProcessBuilder pb = new ProcessBuilder("node", scriptPath);
            pb.environment().put("PUTER_AUTH_TOKEN", puterAuthToken);
            pb.environment().put("PUTER_MODEL", puterModel);
            
            // Set working directory to project root
            pb.directory(new File("/Users/Siddharth/Documents/Ai_interviewerFSD"));

            Process process = pb.start();

            // Write payload to stdin
            try (OutputStream os = process.getOutputStream()) {
                os.write(inputJson.getBytes(StandardCharsets.UTF_8));
            }

            // Read stdout
            StringBuilder stdout = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    stdout.append(line);
                }
            }

            // Read stderr
            StringBuilder stderr = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getErrorStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    stderr.append(line);
                }
            }

            boolean finished = process.waitFor(120, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new IllegalStateException("Puter bridge timed out");
            }

            if (process.exitValue() != 0) {
                throw new IllegalStateException("Puter bridge failed: " + stderr.toString().trim());
            }

            JsonNode response = objectMapper.readTree(stdout.toString());
            return response.path("text").asText().trim();

        } catch (Exception ex) {
            throw new IllegalStateException("Failed to call Puter bridge: " + ex.getMessage(), ex);
        }
    }

    private JsonNode parseJson(String raw) {
        String cleaned = raw == null ? "" : raw.trim();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replace("```json", "").replace("```", "").trim();
        }
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start >= 0 && end > start) {
            cleaned = cleaned.substring(start, end + 1);
        }
        try {
            return objectMapper.readTree(cleaned);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to parse Gemini JSON from Puter bridge", ex);
        }
    }
}
