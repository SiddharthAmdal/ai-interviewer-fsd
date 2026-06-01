package com.aiinterviewer.service;

import com.aiinterviewer.dto.InterviewSessionResponse;
import com.aiinterviewer.dto.ProfileAnalysisResponse;
import com.aiinterviewer.dto.StartInterviewRequest;
import com.aiinterviewer.model.Answer;
import com.aiinterviewer.model.InterviewSession;
import com.aiinterviewer.model.Question;
import com.aiinterviewer.model.User;
import com.aiinterviewer.repository.AnswerRepository;
import com.aiinterviewer.repository.InterviewSessionRepository;
import com.aiinterviewer.repository.QuestionRepository;
import com.aiinterviewer.repository.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class InterviewService {

    private final InterviewSessionRepository sessionRepository;
    private final QuestionRepository questionRepository;
    private final AnswerRepository answerRepository;
    private final UserRepository userRepository;
    private final QuestionCatalogService questionCatalogService;
    private final InterviewAiService interviewAiService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public InterviewService(InterviewSessionRepository sessionRepository,
                            QuestionRepository questionRepository,
                            AnswerRepository answerRepository,
                            UserRepository userRepository,
                            QuestionCatalogService questionCatalogService,
                            InterviewAiService interviewAiService) {
        this.sessionRepository = sessionRepository;
        this.questionRepository = questionRepository;
        this.answerRepository = answerRepository;
        this.userRepository = userRepository;
        this.questionCatalogService = questionCatalogService;
        this.interviewAiService = interviewAiService;
    }

    public ProfileAnalysisResponse analyzeProfile(String roleMode, String selectedRole, String resumeText, String jobDescriptionText) {
        InterviewAiService.CandidateProfile profile = interviewAiService.analyzeCandidateProfile(
                resumeText,
                jobDescriptionText,
                "Select Role".equalsIgnoreCase(roleMode) ? selectedRole : ""
        );
        return new ProfileAnalysisResponse(
                roleMode,
                profile.role(),
                profile.skills(),
                profile.jdFocus(),
                resumeText,
                jobDescriptionText
        );
    }

    @Transactional
    public InterviewSessionResponse startSession(String userEmail, StartInterviewRequest request) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        String role = request.getAnalyzedRole() == null || request.getAnalyzedRole().isBlank()
                ? request.getSelectedRole()
                : request.getAnalyzedRole();

        InterviewSession session = new InterviewSession();
        session.setUser(user);
        session.setRole(role);
        session.setRoleMode(request.getRoleMode());
        session.setTargetLevel(request.getTargetLevel());
        session.setInterviewerTone(request.getInterviewerTone());
        session.setInterviewerPersona(request.getInterviewerPersona());
        session.setQuestionCount(request.getQuestionCount());
        session.setCurrentQuestionIndex(0);
        session.setCompleted(false);
        session.setTotalScore(0.0);
        session.setDifficulty(request.getInterviewerTone());
        session.setTopic(request.getTargetLevel());
        session.setAnalysisFocus(request.getAnalysisFocus());
        session.setResumeText(request.getResumeText());
        session.setJobDescriptionText(request.getJobDescriptionText());
        session.setDetectedSkills(String.join("\n", request.getSkills()));
        session = sessionRepository.save(session);

        List<PlannedQuestion> plannedQuestions = buildInterviewQuestions(
                role,
                request.getSkills(),
                request.getJobDescriptionText(),
                request.getQuestionCount(),
                request.getInterviewerPersona()
        );

        List<Question> entities = new ArrayList<>();
        for (int i = 0; i < plannedQuestions.size(); i++) {
            Question question = new Question();
            question.setSession(session);
            question.setQuestionOrder(i);
            question.setQuestionText(plannedQuestions.get(i).text());
            question.setSource(plannedQuestions.get(i).source());
            entities.add(question);
        }
        questionRepository.saveAll(entities);
        session.setQuestionCount(entities.size());
        return getSession(userEmail, session.getId());
    }

    @Transactional(readOnly = true)
    public InterviewSessionResponse getSession(String userEmail, Long sessionId) {
        InterviewSession session = validateSessionOwnership(userEmail, sessionId);
        return toSessionResponse(session);
    }

    @Transactional
    public InterviewSessionResponse submitAnswer(String userEmail, Long questionId, String answerText) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new IllegalArgumentException("Question not found"));

        InterviewSession session = validateSessionOwnership(userEmail, question.getSession().getId());
        InterviewAiService.AnswerEvaluation evaluation = interviewAiService.evaluateAnswer(
                question.getQuestionText(),
                answerText,
                session.getRole(),
                session.getInterviewerTone(),
                session.getInterviewerPersona()
        );

        Answer answer = Optional.ofNullable(question.getAnswer()).orElseGet(Answer::new);
        answer.setQuestion(question);
        answer.setAnswerText(answerText);
        answer.setStrengths(evaluation.strengths());
        answer.setImprovements(evaluation.improvements());
        answer.setCompetenciesJson(writeJson(evaluation.competencies()));
        answer.setEvidenceJson(writeJson(evaluation.evidence()));
        answer.setFeedback("Strengths: " + evaluation.strengths() + "\nImprovements: " + evaluation.improvements());
        answer.setScore((double) evaluation.score());
        answerRepository.save(answer);
        question.setAnswer(answer);

        question.setReferenceAnswer(interviewAiService.generateReferenceAnswer(
                question.getQuestionText(),
                session.getRole(),
                session.getInterviewerTone(),
                session.getInterviewerPersona()
        ));
        question.setInterviewerReply(interviewAiService.generateInterviewerReply(
                question.getQuestionText(),
                answerText,
                session.getRole(),
                session.getInterviewerTone(),
                session.getInterviewerPersona(),
                evaluation.score(),
                evaluation.strengths(),
                evaluation.improvements()
        ));
        questionRepository.save(question);

        maybeInsertFollowup(session, question, answerText, evaluation.score());
        recalculateSession(session);
        return toSessionResponse(session);
    }

    @Transactional
    public InterviewSessionResponse updateCurrentIndex(String userEmail, Long sessionId, Integer currentIndex) {
        InterviewSession session = validateSessionOwnership(userEmail, sessionId);
        int lastIndex = Math.max(0, session.getQuestions().size() - 1);
        session.setCurrentQuestionIndex(Math.max(0, Math.min(lastIndex, currentIndex)));
        sessionRepository.save(session);
        return toSessionResponse(session);
    }

    @Transactional
    public InterviewSessionResponse stopSession(String userEmail, Long sessionId) {
        InterviewSession session = validateSessionOwnership(userEmail, sessionId);
        session.setCompleted(true);
        recalculateSession(session);
        return toSessionResponse(session);
    }

    @Transactional(readOnly = true)
    public String loadReport(String userEmail, Long sessionId) {
        InterviewSession session = validateSessionOwnership(userEmail, sessionId);
        if (session.getDebriefReport() == null || session.getDebriefReport().isBlank()) {
            throw new IllegalArgumentException("No interview report is available for this session yet.");
        }
        return session.getDebriefReport();
    }

    @Transactional(readOnly = true)
    public List<InterviewSessionResponse> dashboard(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        return sessionRepository.findByUserOrderByIdDesc(user).stream()
                .map(this::toSessionResponse)
                .toList();
    }

    private List<PlannedQuestion> buildInterviewQuestions(String role, List<String> skills, String jobDescriptionText,
                                                          int count, String persona) {
        List<String> filteredSkills = interviewAiService.filterSkillsForRole(skills, role);
        StringBuilder query = new StringBuilder("Role: ").append(role);
        if (!filteredSkills.isEmpty()) {
            query.append(". Skills: ").append(String.join(", ", filteredSkills.subList(0, Math.min(8, filteredSkills.size()))));
        }
        String jd = jobDescriptionText == null ? "" : jobDescriptionText.trim();
        if (!jd.isBlank()) {
            query.append(". Job Description Context: ").append(jd.length() > 800 ? jd.substring(0, 800) : jd);
        }

        int customCount = Math.max(1, count / 3);
        int ragCount = Math.max(1, count - customCount);

        List<String> ragQuestions = questionCatalogService.retrieveQuestions(
                query.toString(),
                ragCount,
                interviewAiService.preferredCategoriesForRole(role)
        );
        List<String> customQuestions = interviewAiService.generateCustomQuestions(role, filteredSkills, jd, customCount, persona);

        LinkedHashMap<String, String> combined = new LinkedHashMap<>();
        int ragIndex = 0;
        int customIndex = 0;
        while (combined.size() < count && (ragIndex < ragQuestions.size() || customIndex < customQuestions.size())) {
            if (ragIndex < ragQuestions.size()) {
                combined.putIfAbsent(ragQuestions.get(ragIndex++), "RAG");
            }
            if (combined.size() >= count) {
                break;
            }
            if (customIndex < customQuestions.size()) {
                combined.putIfAbsent(customQuestions.get(customIndex++), "CUSTOM");
            }
        }

        if (combined.size() < count) {
            for (String fallback : questionCatalogService.retrieveQuestions(query.toString(), count, List.of())) {
                combined.putIfAbsent(fallback, "RAG");
                if (combined.size() >= count) {
                    break;
                }
            }
        }

        return combined.entrySet().stream()
                .limit(count)
                .map(entry -> new PlannedQuestion(entry.getKey(), entry.getValue()))
                .toList();
    }

    private void maybeInsertFollowup(InterviewSession session, Question question, String answerText, int score) {
        String source = question.getSource() == null ? "" : question.getSource().toUpperCase(Locale.ROOT);
        if (source.contains("FOLLOW-UP")) {
            return;
        }
        List<Question> currentQuestions = questionRepository.findBySessionIdOrderByQuestionOrderAscIdAsc(session.getId());
        boolean alreadyHasFollowup = currentQuestions.stream()
                .anyMatch(item -> item.getQuestionOrder() != null
                        && question.getQuestionOrder() != null
                        && item.getQuestionOrder() == question.getQuestionOrder() + 1
                        && item.getSource() != null
                        && item.getSource().toUpperCase(Locale.ROOT).contains("FOLLOW-UP"));
        if (alreadyHasFollowup) {
            return;
        }

        String followup = interviewAiService.generateFollowupQuestion(
                question.getQuestionText(),
                answerText,
                session.getRole(),
                score,
                session.getInterviewerTone(),
                session.getInterviewerPersona()
        );
        if (followup == null || followup.isBlank()) {
            return;
        }
        boolean duplicate = currentQuestions.stream()
                .anyMatch(item -> item.getQuestionText() != null && item.getQuestionText().equalsIgnoreCase(followup));
        if (duplicate) {
            return;
        }

        int insertAt = question.getQuestionOrder() == null ? session.getQuestions().size() : question.getQuestionOrder() + 1;
        for (Question existing : currentQuestions) {
            if (existing.getQuestionOrder() != null && existing.getQuestionOrder() >= insertAt) {
                existing.setQuestionOrder(existing.getQuestionOrder() + 1);
            }
        }
        questionRepository.saveAll(currentQuestions);

        Question generated = new Question();
        generated.setSession(session);
        generated.setQuestionOrder(insertAt);
        generated.setQuestionText(followup.trim());
        generated.setSource("FOLLOW-UP");
        questionRepository.save(generated);
        session.setQuestionCount(currentQuestions.size() + 1);
    }

    private void recalculateSession(InterviewSession session) {
        List<Question> questions = questionRepository.findBySessionIdOrderByQuestionOrderAscIdAsc(session.getId());
        session.setQuestions(questions);

        double total = 0.0;
        int answered = 0;
        List<String> answeredQuestionTexts = new ArrayList<>();
        List<String> answers = new ArrayList<>();
        List<InterviewAiService.AnswerEvaluation> evaluations = new ArrayList<>();

        for (Question question : questions) {
            Answer answer = answerFor(question);
            if (answer != null && answer.getScore() != null) {
                total += answer.getScore();
                answered++;
                answeredQuestionTexts.add(question.getQuestionText());
                answers.add(answer.getAnswerText());
                evaluations.add(new InterviewAiService.AnswerEvaluation(
                        answer.getScore().intValue(),
                        firstNonBlank(answer.getStrengths(), "Strengths were not captured."),
                        firstNonBlank(answer.getImprovements(), "Improvements were not captured."),
                        readCompetencies(answer.getCompetenciesJson()),
                        readEvidence(answer.getEvidenceJson())
                ));
            }
        }

        session.setTotalScore(total);
        if (answered > 0) {
            Map<String, Double> averageCompetencies = averageCompetencies(evaluations);
            double averageScore = total / answered;
            InterviewAiService.BenchmarkResult benchmark = interviewAiService.benchmark(
                    session.getRole(),
                    session.getTargetLevel(),
                    averageScore,
                    averageCompetencies
            );
            session.setBenchmarkPercentile(benchmark.percentile());
            session.setBenchmarkBand(benchmark.band());

            if (Boolean.TRUE.equals(session.getCompleted()) || answered == questions.size()) {
                session.setCompleted(true);
                InterviewAiService.HiringSignal signal = interviewAiService.summarizeHiringSignal(
                        session.getRole(),
                        session.getTargetLevel(),
                        session.getInterviewerTone(),
                        session.getInterviewerPersona(),
                        answeredQuestionTexts,
                        answers,
                        evaluations
                );
                session.setHiringDecision(signal.decision());
                session.setHiringRationale(signal.rationale());
                session.setHiringEvidence(String.join("\n", signal.evidence()));
                session.setDebriefReport(interviewAiService.generateDebriefReport(
                        session.getRole(),
                        session.getTargetLevel(),
                        session.getInterviewerTone(),
                        session.getInterviewerPersona(),
                        answeredQuestionTexts,
                        answers,
                        evaluations,
                        benchmark,
                        signal
                ));
            }
        }

        sessionRepository.save(session);
    }

    private InterviewSessionResponse toSessionResponse(InterviewSession session) {
        List<Question> questions = questionRepository.findBySessionIdOrderByQuestionOrderAscIdAsc(session.getId());
        session.setQuestions(questions);

        int answeredCount = 0;
        double totalScore = session.getTotalScore() == null ? 0.0 : session.getTotalScore();
        List<InterviewSessionResponse.QuestionState> states = new ArrayList<>();
        List<InterviewAiService.AnswerEvaluation> evaluations = new ArrayList<>();

        for (Question question : questions) {
            Answer answer = answerFor(question);
            Map<String, Integer> competencies = answer == null ? Map.of() : readCompetencies(answer.getCompetenciesJson());
            if (answer != null && answer.getScore() != null) {
                answeredCount++;
                evaluations.add(new InterviewAiService.AnswerEvaluation(
                        answer.getScore().intValue(),
                        firstNonBlank(answer.getStrengths(), ""),
                        firstNonBlank(answer.getImprovements(), ""),
                        competencies,
                        readEvidence(answer.getEvidenceJson())
                ));
            }
            states.add(new InterviewSessionResponse.QuestionState(
                    question.getId(),
                    question.getQuestionOrder(),
                    firstNonBlank(question.getSource(), "RAG"),
                    question.getQuestionText(),
                    answer == null ? null : answer.getAnswerText(),
                    answer == null ? null : answer.getScore(),
                    answer == null ? null : firstNonBlank(answer.getStrengths(), null),
                    answer == null ? null : firstNonBlank(answer.getImprovements(), null),
                    question.getReferenceAnswer(),
                    question.getInterviewerReply(),
                    competencies
            ));
        }

        Map<String, Double> averageCompetencies = averageCompetencies(evaluations);
        Double averageScore = answeredCount == 0 ? null : totalScore / answeredCount;
        List<String> skills = session.getDetectedSkills() == null || session.getDetectedSkills().isBlank()
                ? List.of()
                : List.of(session.getDetectedSkills().split("\\R"));
        List<String> hiringEvidence = session.getHiringEvidence() == null || session.getHiringEvidence().isBlank()
                ? List.of()
                : List.of(session.getHiringEvidence().split("\\R"));

        return new InterviewSessionResponse(
                session.getId(),
                session.getRoleMode(),
                session.getRole(),
                session.getTargetLevel(),
                session.getInterviewerTone(),
                session.getInterviewerPersona(),
                session.getQuestionCount(),
                session.getCurrentQuestionIndex(),
                answeredCount,
                Boolean.TRUE.equals(session.getCompleted()),
                totalScore,
                averageScore,
                session.getAnalysisFocus(),
                skills,
                session.getBenchmarkPercentile(),
                session.getBenchmarkBand(),
                session.getHiringDecision(),
                session.getHiringRationale(),
                hiringEvidence,
                session.getDebriefReport(),
                averageCompetencies,
                states,
                session.getCreatedAt()
        );
    }

    private Map<String, Double> averageCompetencies(List<InterviewAiService.AnswerEvaluation> evaluations) {
        Map<String, Double> averages = new LinkedHashMap<>();
        if (evaluations.isEmpty()) {
            return averages;
        }
        Map<String, Double> sums = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (InterviewAiService.AnswerEvaluation evaluation : evaluations) {
            for (Map.Entry<String, Integer> entry : evaluation.competencies().entrySet()) {
                sums.merge(entry.getKey(), entry.getValue().doubleValue(), Double::sum);
                counts.merge(entry.getKey(), 1, Integer::sum);
            }
        }
        for (Map.Entry<String, Double> entry : sums.entrySet()) {
            averages.put(entry.getKey(), Math.round((entry.getValue() / counts.get(entry.getKey())) * 100.0) / 100.0);
        }
        return averages;
    }

    private Map<String, Integer> readCompetencies(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(rawJson, new TypeReference<Map<String, Integer>>() {});
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    private List<String> readEvidence(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(rawJson, new TypeReference<List<String>>() {});
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private String writeJson(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize JSON", ex);
        }
    }

    private String firstNonBlank(String preferred, String fallback) {
        return preferred == null || preferred.isBlank() ? fallback : preferred;
    }

    private Answer answerFor(Question question) {
        if (question.getAnswer() != null) {
            return question.getAnswer();
        }
        if (question.getId() == null) {
            return null;
        }
        return answerRepository.findByQuestionId(question.getId()).orElse(null);
    }

    private InterviewSession validateSessionOwnership(String userEmail, Long sessionId) {
        InterviewSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Session not found"));

        if (!session.getUser().getEmail().equals(userEmail)) {
            throw new IllegalArgumentException("Unauthorized access to session");
        }
        return session;
    }

    private record PlannedQuestion(String text, String source) {
    }
}
