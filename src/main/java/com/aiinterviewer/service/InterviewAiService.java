package com.aiinterviewer.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class InterviewAiService {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("[a-zA-Z][a-zA-Z0-9+.#/\\-]{1,24}");
    private static final List<String> KNOWN_ROLES = List.of("Backend", "AI Engineer", "Data Scientist", "Fullstack");
    private static final List<String> COMPETENCY_DIMENSIONS = List.of(
            "Technical Depth", "Communication", "System Thinking", "Practicality", "Trade-offs"
    );
    private static final Map<String, String> PERSONA_INSTRUCTIONS = Map.of(
            "Friendly Mentor", "Warm, encouraging, and coaching-oriented while still technically accurate.",
            "FAANG Bar Raiser", "Highly rigorous, depth-focused, and strict about trade-offs and scale.",
            "Startup CTO", "Pragmatic, product-minded, and focused on speed, ownership, and impact."
    );
    private static final Map<String, Integer> TONE_SCORE_BIAS = Map.of(
            "easy", 1,
            "medium", 0,
            "strict", -1
    );
    private static final Map<String, Double> LEVEL_BASE_EXPECTED = Map.of(
            "Intern", 4.8,
            "Junior", 5.8,
            "Mid", 6.8,
            "Senior", 7.8
    );
    private static final Map<String, Double> ROLE_EXPECTED_DELTA = Map.of(
            "Backend", 0.1,
            "AI Engineer", 0.2,
            "Data Scientist", 0.15,
            "Fullstack", 0.05
    );
    private static final Map<String, List<String>> ROLE_CATEGORY_HINTS = Map.of(
            "Backend", List.of("Backend Development", "System Design", "Software Engineering"),
            "AI Engineer", List.of("Machine Learning", "Data Science", "System Design"),
            "Data Scientist", List.of("Data Science", "Machine Learning"),
            "Fullstack", List.of("Software Engineering", "Backend Development", "System Design")
    );
    private static final Map<String, List<String>> ROLE_SKILL_HINTS = Map.of(
            "Backend", List.of("api", "backend", "database", "sql", "microservice", "docker", "kubernetes", "redis", "system"),
            "AI Engineer", List.of("machine", "deep", "nlp", "pytorch", "tensorflow", "mlops", "llm", "vector"),
            "Data Scientist", List.of("data", "statistics", "python", "pandas", "numpy", "scikit", "experiment", "analytics"),
            "Fullstack", List.of("frontend", "backend", "react", "node", "javascript", "typescript", "api", "database")
    );
    private static final Set<String> FULLSTACK_BLOCKLIST = Set.of(
            "machine learning", "deep learning", "nlp", "pytorch", "tensorflow", "mlops", "hadoop", "spark"
    );

    private final GeminiService geminiService;

    public InterviewAiService(GeminiService geminiService) {
        this.geminiService = geminiService;
    }

    public CandidateProfile analyzeCandidateProfile(String resumeText, String jobDescription, String selectedRole) {
        String safeResume = safeText(resumeText);
        String safeJobDescription = safeText(jobDescription);
        String manualRole = selectedRole == null || selectedRole.isBlank() ? "" : normalizeRoleName(selectedRole, "Backend");
        String fallbackRole = manualRole.isBlank()
                ? heuristicRoleFromText(safeJobDescription, safeResume, "Backend")
                : manualRole;

        if (geminiService.isConfigured()) {
            try {
                JsonNode node = geminiService.generateJson(
                        "You are an expert technical recruiter and hiring manager.",
                        "Analyze the candidate profile for technical interview preparation.\n"
                                + "Return strict JSON only with keys: role, skills, jdFocus.\n"
                                + "- Figure out what's the closest associated role in the market for this particular Job Description by understanding \n"
                                + "- skills must be a JSON array of 6 to 12 lowercase technical skills\n"
                                + "- jdFocus must be one short sentence\n\n"
                                + "Job Description:\n" + (safeJobDescription.isBlank() ? "[none provided]" : safeJobDescription) + "\n\n"
                                + "Resume:\n" + truncate(safeResume, 6000)
                );
                String role = manualRole.isBlank() ? normalizeRoleName(node.path("role").asText(), fallbackRole) : manualRole;
                List<String> skills = parseSkillList(node.path("skills"));
                if (skills.isEmpty()) {
                    skills = heuristicSkills(safeResume + "\n" + safeJobDescription, 12);
                }
                String jdFocus = normalizeSentence(node.path("jdFocus").asText("Interview focus inferred from available profile context."));
                return new CandidateProfile(role, skills, jdFocus);
            } catch (Exception ignored) {
            }
        }

        return new CandidateProfile(
                fallbackRole,
                heuristicSkills(safeResume + "\n" + safeJobDescription, 12),
                "Interview focus inferred from available profile context."
        );
    }

    public List<String> preferredCategoriesForRole(String role) {
        return ROLE_CATEGORY_HINTS.getOrDefault(normalizeRoleName(role, "Backend"), List.of("Software Engineering"));
    }

    public List<String> filterSkillsForRole(List<String> skills, String role) {
        List<String> hints = ROLE_SKILL_HINTS.getOrDefault(normalizeRoleName(role, "Backend"), List.of());
        List<String> filtered = new ArrayList<>();
        for (String skill : skills) {
            String value = safeText(skill).toLowerCase(Locale.ROOT);
            if (value.isBlank()) {
                continue;
            }
            if ("Fullstack".equalsIgnoreCase(role) && FULLSTACK_BLOCKLIST.contains(value)) {
                continue;
            }
            boolean matches = hints.isEmpty();
            for (String hint : hints) {
                if (value.contains(hint)) {
                    matches = true;
                    break;
                }
            }
            if (matches && !filtered.contains(value)) {
                filtered.add(value);
            }
        }
        return filtered;
    }

    public List<String> generateCustomQuestions(String role, List<String> skills, String jobDescription, int count, String persona) {
        if (count <= 0) {
            return List.of();
        }

        if (geminiService.isConfigured()) {
            try {
                JsonNode node = geminiService.generateJson(
                        "You are a senior interviewer creating practical, technical interview questions.",
                        "Return strict JSON only with key questions.\n"
                                + "questions must be an array of " + count + " unique, concise interview questions.\n"
                                + "Role: " + role + "\n"
                                + "Persona: " + persona + "\n"
                                + "Skills: " + String.join(", ", skills) + "\n"
                                + "Job description context: " + truncate(jobDescription, 800)
                );
                List<String> parsed = parseStringList(node.path("questions"));
                if (!parsed.isEmpty()) {
                    return parsed.stream().limit(count).toList();
                }
            } catch (Exception ignored) {
            }
        }

        List<String> seedSkills = skills.isEmpty() ? List.of(role.toLowerCase(Locale.ROOT)) : skills;
        List<String> templates = List.of(
                "Tell me about a challenging %s project you shipped and the trade-offs you made.",
                "How would you debug a production issue involving %s under time pressure?",
                "What would you improve first if you inherited a codebase centered around %s?",
                "How would you explain the business impact of your %s decisions to a non-technical stakeholder?"
        );

        LinkedHashSet<String> questions = new LinkedHashSet<>();
        int i = 0;
        while (questions.size() < count) {
            String skill = seedSkills.get(i % seedSkills.size());
            String template = templates.get(i % templates.size());
            questions.add(String.format(template, skill));
            i++;
        }
        return new ArrayList<>(questions);
    }

    public AnswerEvaluation evaluateAnswer(String question, String answer, String role, String tone, String persona) {
        int heuristicScore = finalScore(heuristicScore(question, answer), tone);
        String fallbackStrengths = deriveStrength(question, answer);
        String fallbackImprovements = deriveWeakness(question, answer);
        Map<String, Integer> fallbackCompetencies = heuristicCompetencies(question, answer, heuristicScore);

        if (geminiService.isConfigured()) {
            try {
                JsonNode node = geminiService.generateJson(
                        "You are a precise interview rubric grader.",
                        "Evaluate the answer and return strict JSON only with keys: score, strengths, improvements, competencies.\n"
                                + "competencies must be an object with integer values from 1 to 10 and these exact keys: "
                                + String.join(", ", COMPETENCY_DIMENSIONS) + ".\n"
                                + "Role: " + role + "\n"
                                + "Interviewer tone: " + normalizeToneLabel(tone) + "\n"
                                + "Interviewer persona: " + persona + " (" + PERSONA_INSTRUCTIONS.getOrDefault(persona, "") + ")\n"
                                + "Question: " + question + "\n"
                                + "Candidate answer: " + answer
                );
                int score = clampScore(node.path("score").asInt(heuristicScore));
                score = finalScore(score, tone);
                String strengths = normalizeSentence(node.path("strengths").asText(fallbackStrengths));
                String improvements = normalizeSentence(node.path("improvements").asText(fallbackImprovements));
                Map<String, Integer> competencies = sanitizeCompetencies(node.path("competencies"), fallbackCompetencies, score);
                List<String> evidence = topGroundedPhrases(question, answer, 3);
                return new AnswerEvaluation(score, strengths, improvements, competencies, evidence);
            } catch (Exception ignored) {
            }
        }

        List<String> evidence = topGroundedPhrases(question, answer, 3);
        return new AnswerEvaluation(heuristicScore, fallbackStrengths, fallbackImprovements, fallbackCompetencies, evidence);
    }

    public String generateReferenceAnswer(String question, String role, String tone, String persona) {
        if (geminiService.isConfigured()) {
            try {
                return geminiService.generateText(
                        "You are an expert technical interviewer.",
                        "Write a strong reference answer for the following interview question.\n"
                                + "Keep it practical, structured, and 4 to 7 sentences.\n"
                                + "Role: " + role + "\n"
                                + "Tone: " + normalizeToneLabel(tone) + "\n"
                                + "Persona: " + persona + "\n"
                                + "Question: " + question
                ).trim();
            } catch (Exception ignored) {
            }
        }

        return "A strong answer would explain the approach, call out the main technical trade-offs, describe a concrete implementation example, and close with how success would be measured in production.";
    }

    public String generateInterviewerReply(String question, String answer, String role, String tone, String persona, int score,
                                           String strengths, String improvements) {
        if (geminiService.isConfigured()) {
            try {
                return geminiService.generateText(
                        "You are role-playing as a thoughtful technical interviewer.",
                        "Reply to the candidate in 2 to 4 sentences.\n"
                                + "Be consistent with the requested tone and persona.\n"
                                + "Role: " + role + "\n"
                                + "Tone: " + normalizeToneLabel(tone) + "\n"
                                + "Persona: " + persona + "\n"
                                + "Question: " + question + "\n"
                                + "Candidate answer: " + answer + "\n"
                                + "Score: " + score + "/10\n"
                                + "Strengths: " + strengths + "\n"
                                + "Improvements: " + improvements
                ).trim();
            } catch (Exception ignored) {
            }
        }

        if (score >= 8) {
            return "That answer shows solid judgment and good technical grounding. I would still push you to quantify impact and make the trade-offs even more explicit.";
        }
        if (score >= 5) {
            return "You’re pointing in the right direction, but I’d want a more structured walkthrough and one concrete production example. Make the trade-offs and operational details more visible.";
        }
        return "I’m not yet hearing enough technical depth to trust this in production. Reframe the answer around approach, why it works, one example, and the trade-offs you would manage.";
    }

    public String generateFollowupQuestion(String question, String answer, String role, int score, String tone, String persona) {
        if (score > 5 && score < 8) {
            return "";
        }

        if (geminiService.isConfigured()) {
            try {
                return geminiService.generateText(
                        "You are a technical interviewer creating one adaptive follow-up question.",
                        "Return only the follow-up question.\n"
                                + "Generate a deeper follow-up when the score is high, or a clarifying recovery question when the score is low.\n"
                                + "Role: " + role + "\n"
                                + "Tone: " + normalizeToneLabel(tone) + "\n"
                                + "Persona: " + persona + "\n"
                                + "Original question: " + question + "\n"
                                + "Candidate answer: " + answer + "\n"
                                + "Score: " + score + "/10"
                ).trim();
            } catch (Exception ignored) {
            }
        }

        if (score <= 5) {
            return "Can you walk me through a concrete example and explain the trade-offs you would consider step by step?";
        }
        return "How would your approach change at much higher scale, and what would be the first failure mode you would plan around?";
    }

    public HiringSignal summarizeHiringSignal(String role, String level, String tone, String persona,
                                              List<String> questions, List<String> answers, List<AnswerEvaluation> evaluations) {
        if (evaluations.isEmpty()) {
            return new HiringSignal("NO_HIRE", "No evaluated answers were available for the session.", List.of());
        }

        if (geminiService.isConfigured()) {
            try {
                StringBuilder body = new StringBuilder();
                for (int i = 0; i < evaluations.size(); i++) {
                    body.append("Question ").append(i + 1).append(": ").append(questions.get(i)).append('\n');
                    body.append("Answer: ").append(answers.get(i)).append('\n');
                    body.append("Score: ").append(evaluations.get(i).score()).append("/10\n\n");
                }
                JsonNode node = geminiService.generateJson(
                        "You are a hiring committee summarizing an interview signal.",
                        "Return strict JSON with keys decision, rationale, evidence.\n"
                                + "decision must be one of STRONG_HIRE, HIRE, HOLD, NO_HIRE.\n"
                                + "evidence must be a short array of bullet-ready strings.\n"
                                + "Role: " + role + "\n"
                                + "Level: " + level + "\n"
                                + "Tone: " + normalizeToneLabel(tone) + "\n"
                                + "Persona: " + persona + "\n\n"
                                + body
                );
                String decision = node.path("decision").asText("NO_HIRE").toUpperCase(Locale.ROOT);
                String rationale = normalizeSentence(node.path("rationale").asText("The interview did not show enough signal yet."));
                List<String> evidence = parseStringList(node.path("evidence"));
                return new HiringSignal(decision, rationale, evidence);
            } catch (Exception ignored) {
            }
        }

        return heuristicHiringSignal(evaluations);
    }

    public String generateDebriefReport(String role, String level, String tone, String persona,
                                        List<String> questions, List<String> answers, List<AnswerEvaluation> evaluations,
                                        BenchmarkResult benchmark, HiringSignal hiringSignal) {
        StringBuilder report = new StringBuilder();
        report.append("# Interview Debrief\n\n");
        report.append("- Role: ").append(role).append('\n');
        report.append("- Level: ").append(level).append('\n');
        report.append("- Interviewer: ").append(persona).append(" (").append(normalizeToneLabel(tone)).append(")\n");
        report.append("- Benchmark: ").append(benchmark.percentile()).append("th percentile")
                .append(" (").append(benchmark.band()).append(")\n");
        report.append("- Hiring Signal: ").append(hiringSignal.decision()).append("\n\n");

        for (int i = 0; i < evaluations.size(); i++) {
            AnswerEvaluation evaluation = evaluations.get(i);
            report.append("## Question ").append(i + 1).append('\n');
            report.append("**Prompt:** ").append(questions.get(i)).append("\n\n");
            report.append("**Answer:** ").append(answers.get(i)).append("\n\n");
            report.append("**Score:** ").append(evaluation.score()).append("/10\n\n");
            report.append("**Strengths:** ").append(evaluation.strengths()).append("\n\n");
            report.append("**Improvements:** ").append(evaluation.improvements()).append("\n\n");
        }

        report.append("## Overall Hiring Readout\n\n");
        report.append(hiringSignal.rationale()).append("\n\n");
        if (!hiringSignal.evidence().isEmpty()) {
            for (String item : hiringSignal.evidence()) {
                report.append("- ").append(item).append('\n');
            }
        }
        return report.toString();
    }

    public BenchmarkResult benchmark(String role, String level, double avgScore, Map<String, Double> competencies) {
        double base = LEVEL_BASE_EXPECTED.getOrDefault(level, 6.8) + ROLE_EXPECTED_DELTA.getOrDefault(role, 0.1);
        double compAvg = competencies.isEmpty()
                ? avgScore
                : competencies.values().stream().mapToDouble(Double::doubleValue).average().orElse(avgScore);
        double blended = (avgScore * 0.75) + (compAvg * 0.25);
        double delta = blended - base;
        int percentile = Math.max(5, Math.min(99, (int) Math.round(50 + (delta * 18))));
        String band = percentile >= 75 ? "Above Expected" : percentile >= 45 ? "At Expected" : "Below Expected";
        return new BenchmarkResult(percentile, band);
    }

    private HiringSignal heuristicHiringSignal(List<AnswerEvaluation> evaluations) {
        double average = evaluations.stream().mapToInt(AnswerEvaluation::score).average().orElse(0.0);
        String decision;
        if (average >= 8.0) {
            decision = "HIRE";
        } else if (average >= 6.0) {
            decision = "HOLD";
        } else {
            decision = "NO_HIRE";
        }
        List<String> evidence = evaluations.stream()
                .sorted(Comparator.comparingInt(AnswerEvaluation::score).reversed())
                .limit(3)
                .map(item -> "Scored " + item.score() + "/10 with strengths around " + item.strengths())
                .toList();
        String rationale = average >= 6.0
                ? "The interview showed usable signal, with room to make communication and trade-offs more consistent."
                : "The interview did not show enough reliable technical depth and execution detail for a pass yet.";
        return new HiringSignal(decision, rationale, evidence);
    }

    private Map<String, Integer> sanitizeCompetencies(JsonNode node, Map<String, Integer> fallback, int score) {
        Map<String, Integer> values = new LinkedHashMap<>();
        for (String dimension : COMPETENCY_DIMENSIONS) {
            int raw = node.path(dimension).asInt(fallback.getOrDefault(dimension, score));
            raw = Math.max(score - 3, Math.min(score + 3, raw));
            values.put(dimension, clampScore(raw));
        }
        return values;
    }

    private Map<String, Integer> heuristicCompetencies(String question, String answer, int overallScore) {
        String lower = safeText(answer).toLowerCase(Locale.ROOT);
        int length = tokenize(answer).size();
        int richness = technicalRichness(answer);
        boolean relevant = isRelevantToQuestion(question, answer);

        Map<String, Integer> values = new LinkedHashMap<>();
        values.put("Technical Depth", clampScore(Math.max(overallScore - 1, 2) + (richness >= 4 ? 1 : 0)));
        values.put("Communication", clampScore(3 + (length >= 12 ? 1 : 0) + (length >= 25 ? 1 : 0)
                + (containsAny(lower, "first", "then", "finally", "because") ? 1 : 0)));
        values.put("System Thinking", clampScore(2 + (containsAny(lower, "scale", "latency", "throughput", "reliability", "monitoring") ? 2 : 0)
                + (containsAny(lower, "distributed", "queue") ? 1 : 0) + (relevant ? 1 : 0)));
        values.put("Practicality", clampScore(2 + (containsAny(lower, "for example", "example", "e.g", "such as") ? 2 : 0)
                + (containsAny(lower, "implemented", "used", "built", "deployed") ? 1 : 0) + (hasDigit(lower) ? 1 : 0)));
        values.put("Trade-offs", clampScore(1 + (containsAny(lower, "trade-off", "tradeoff", "pros", "cons", "however") ? 3 : 0)
                + (lower.contains("because") ? 1 : 0)));
        return values;
    }

    private int heuristicScore(String question, String answer) {
        Set<String> qTokens = new LinkedHashSet<>(tokenize(question));
        List<String> aTokens = tokenize(answer);
        if (aTokens.isEmpty()) {
            return 1;
        }

        int overlap = 0;
        for (String token : aTokens) {
            if (qTokens.contains(token)) {
                overlap++;
            }
        }

        int length = aTokens.size();
        int score = 1;
        if (length >= 4) {
            score = 2;
        }
        if (length >= 10) {
            score = 3;
        }
        if (overlap >= 1) {
            score = Math.max(score, 4);
        }
        if (overlap >= 3) {
            score = Math.max(score, 6);
        }
        if (overlap >= 6) {
            score = Math.max(score, 7);
        }
        if (length >= 25 && overlap >= 3) {
            score++;
        }
        if (length >= 45 && overlap >= 5) {
            score++;
        }

        int richness = technicalRichness(answer);
        if (richness >= 3) {
            score = Math.max(score, 6);
        }
        if (richness >= 5 && length >= 20) {
            score = Math.max(score, 7);
        }
        if (richness >= 6 && overlap >= 1 && length >= 28) {
            score = Math.max(score, 8);
        }

        if (isLowSignalAnswer(answer) || isProfane(answer)) {
            return 1;
        }
        if (!isRelevantToQuestion(question, answer)) {
            return Math.min(score, 2);
        }
        return clampScore(score);
    }

    private String deriveStrength(String question, String answer) {
        if (isProfane(answer) || isLowSignalAnswer(answer) || !isRelevantToQuestion(question, answer)) {
            return "No clear technical strength shown.";
        }
        List<String> grounded = topGroundedPhrases(question, answer, 2);
        if (grounded.isEmpty()) {
            return "No clear technical strength shown.";
        }
        if (grounded.size() == 1) {
            return "You correctly mentioned \"" + grounded.get(0) + "\", which is relevant to the question.";
        }
        return "You covered relevant points such as \"" + grounded.get(0) + "\" and \"" + grounded.get(1) + "\".";
    }

    private String deriveWeakness(String question, String answer) {
        List<String> aTokens = tokenize(answer);
        String lower = safeText(answer).toLowerCase(Locale.ROOT);
        int overlap = 0;
        Set<String> qTokens = new LinkedHashSet<>(tokenize(question));
        for (String token : aTokens) {
            if (qTokens.contains(token)) {
                overlap++;
            }
        }
        int richness = technicalRichness(answer);

        List<String> missing = new ArrayList<>();
        if (aTokens.size() < 12) {
            missing.add("add more technical depth");
        }
        if (overlap < 2 && richness < 3) {
            missing.add("align the response more directly with the asked question");
        }
        if (!containsAny(lower, "because", "therefore", "so that", "trade-off", "tradeoff", "pros", "cons")) {
            missing.add("explain why your approach works and include a trade-off");
        }
        if (!containsAny(lower, "example", "for instance", "e.g", "such as")) {
            missing.add("include one concrete example");
        }

        if (isProfane(answer)) {
            return "The answer is unprofessional and not technically relevant; provide a respectful, technical response.";
        }
        if (missing.isEmpty()) {
            return "Add implementation details on scale, reliability, and monitoring to make the answer stronger.";
        }
        if (missing.size() == 1) {
            return "You should " + missing.get(0) + ".";
        }
        return "You should " + missing.get(0) + ", and " + missing.get(1) + ".";
    }

    private List<String> topGroundedPhrases(String question, String answer, int limit) {
        Set<String> qTokens = new LinkedHashSet<>(tokenize(question));
        List<String> phrases = Arrays.stream(safeText(answer).split("[\\n,;]+"))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .toList();

        return phrases.stream()
                .map(phrase -> Map.entry(phrase, overlapCount(qTokens, tokenize(phrase))))
                .filter(entry -> entry.getValue() > 0)
                .sorted((a, b) -> {
                    int cmp = Integer.compare(b.getValue(), a.getValue());
                    return cmp != 0 ? cmp : Integer.compare(b.getKey().length(), a.getKey().length());
                })
                .limit(limit)
                .map(Map.Entry::getKey)
                .toList();
    }

    private int overlapCount(Set<String> left, List<String> right) {
        int count = 0;
        for (String token : right) {
            if (left.contains(token)) {
                count++;
            }
        }
        return count;
    }

    private boolean isRelevantToQuestion(String question, String answer) {
        Set<String> qTokens = new LinkedHashSet<>(tokenize(question));
        Set<String> aTokens = new LinkedHashSet<>(tokenize(answer));
        aTokens.retainAll(qTokens);
        return !aTokens.isEmpty();
    }

    private int technicalRichness(String answer) {
        Set<String> tokens = new LinkedHashSet<>(tokenize(answer));
        Set<String> markers = Set.of(
                "missing", "outliers", "correlation", "distribution", "leakage", "regularization", "feature",
                "scalable", "queue", "scheduler", "latency", "throughput", "monitoring", "logging", "retry",
                "idempotent", "docker", "kubernetes", "pytorch", "tensorflow", "sql", "redis", "cache",
                "dataset", "eda", "vector", "embedding", "observability", "sharding"
        );
        tokens.retainAll(markers);
        return tokens.size();
    }

    private boolean isLowSignalAnswer(String answer) {
        List<String> tokens = tokenize(answer);
        Set<String> lowSignal = Set.of("idk", "bro", "whatever", "nothing", "no", "dont", "know");
        return tokens.size() <= 5 && tokens.stream().anyMatch(lowSignal::contains);
    }

    private boolean isProfane(String answer) {
        Set<String> tokens = new LinkedHashSet<>(tokenize(answer));
        tokens.retainAll(Set.of("fuck", "fucking", "shit", "bitch", "asshole", "bastard"));
        return !tokens.isEmpty();
    }

    private int finalScore(int baseScore, String tone) {
        return clampScore(baseScore + TONE_SCORE_BIAS.getOrDefault(normalizeTone(tone), 0));
    }

    private int clampScore(int value) {
        return Math.max(1, Math.min(10, value));
    }

    private String heuristicRoleFromText(String jobDescription, String resumeText, String fallback) {
        String text = (jobDescription + "\n" + resumeText).toLowerCase(Locale.ROOT);
        if (containsAny(text, "pytorch", "tensorflow", "llm", "nlp", "mlops")) {
            return "AI Engineer";
        }
        if (containsAny(text, "hypothesis", "statistics", "ab test", "eda", "regression")) {
            return "Data Scientist";
        }
        if (containsAny(text, "react", "frontend", "full stack", "typescript", "next.js")) {
            return "Fullstack";
        }
        return fallback;
    }

    private List<String> heuristicSkills(String text, int topK) {
        Set<String> preferred = Set.of(
                "python", "java", "go", "rust", "c++", "pytorch", "tensorflow", "sql", "postgres",
                "mongodb", "redis", "docker", "kubernetes", "aws", "gcp", "azure", "spark", "hadoop",
                "react", "node", "node.js", "typescript", "javascript", "fastapi", "django", "flask",
                "llm", "mlops", "airflow", "kafka", "faiss", "numpy", "pandas", "scikit", "xgboost"
        );
        LinkedHashSet<String> skills = new LinkedHashSet<>();
        for (String token : tokenizePreservingDots(text)) {
            String value = token.toLowerCase(Locale.ROOT);
            if (preferred.contains(value)) {
                skills.add(value);
            }
            if (skills.size() >= topK) {
                break;
            }
        }
        return new ArrayList<>(skills);
    }

    private List<String> tokenizePreservingDots(String text) {
        Matcher matcher = TOKEN_PATTERN.matcher(text == null ? "" : text);
        List<String> tokens = new ArrayList<>();
        while (matcher.find()) {
            tokens.add(matcher.group());
        }
        return tokens;
    }

    private List<String> tokenize(String text) {
        return tokenizePreservingDots(text).stream()
                .map(value -> value.toLowerCase(Locale.ROOT))
                .toList();
    }

    private List<String> parseSkillList(JsonNode node) {
        return parseStringList(node).stream()
                .map(value -> value.toLowerCase(Locale.ROOT))
                .distinct()
                .toList();
    }

    private List<String> parseStringList(JsonNode node) {
        List<String> values = new ArrayList<>();
        if (node == null || node.isMissingNode() || node.isNull()) {
            return values;
        }
        if (node.isArray()) {
            for (JsonNode item : node) {
                String value = safeText(item.asText());
                if (!value.isBlank() && !values.contains(value)) {
                    values.add(value);
                }
            }
            return values;
        }
        for (String part : safeText(node.asText()).split("[,;\\n]+")) {
            String value = safeText(part);
            if (!value.isBlank() && !values.contains(value)) {
                values.add(value);
            }
        }
        return values;
    }

    private boolean containsAny(String text, String... terms) {
        for (String term : terms) {
            if (text.contains(term)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasDigit(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.isDigit(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    private String normalizeRoleName(String raw, String fallback) {
        String value = safeText(raw).toLowerCase(Locale.ROOT);
        if (value.isBlank()) {
            return fallback;
        }
        Map<String, String> aliasMap = new HashMap<>();
        aliasMap.put("backend", "Backend");
        aliasMap.put("backend engineer", "Backend");
        aliasMap.put("software engineer", "Backend");
        aliasMap.put("ai engineer", "AI Engineer");
        aliasMap.put("ml engineer", "AI Engineer");
        aliasMap.put("machine learning engineer", "AI Engineer");
        aliasMap.put("data scientist", "Data Scientist");
        aliasMap.put("data science", "Data Scientist");
        aliasMap.put("fullstack", "Fullstack");
        aliasMap.put("full stack", "Fullstack");
        aliasMap.put("full-stack", "Fullstack");
        if (aliasMap.containsKey(value)) {
            return aliasMap.get(value);
        }
        for (String role : KNOWN_ROLES) {
            if (role.toLowerCase(Locale.ROOT).equals(value) || value.contains(role.toLowerCase(Locale.ROOT))) {
                return role;
            }
        }
        return fallback;
    }

    private String normalizeTone(String tone) {
        String value = safeText(tone).toLowerCase(Locale.ROOT);
        return TONE_SCORE_BIAS.containsKey(value) ? value : "medium";
    }

    private String normalizeToneLabel(String tone) {
        String normalized = normalizeTone(tone);
        return normalized.substring(0, 1).toUpperCase(Locale.ROOT) + normalized.substring(1);
    }

    private String safeText(String value) {
        return value == null ? "" : value.trim();
    }

    private String truncate(String value, int maxChars) {
        return value.length() <= maxChars ? value : value.substring(0, maxChars);
    }

    private String normalizeSentence(String value) {
        String cleaned = safeText(value).replaceAll("\\s+", " ");
        if (cleaned.isBlank()) {
            return "";
        }
        if (!cleaned.endsWith(".") && !cleaned.endsWith("!") && !cleaned.endsWith("?")) {
            cleaned += ".";
        }
        return cleaned;
    }

    public record CandidateProfile(String role, List<String> skills, String jdFocus) {
    }

    public record AnswerEvaluation(int score, String strengths, String improvements, Map<String, Integer> competencies, List<String> evidence) {
    }

    public record HiringSignal(String decision, String rationale, List<String> evidence) {
    }

    public record BenchmarkResult(int percentile, String band) {
    }
}
