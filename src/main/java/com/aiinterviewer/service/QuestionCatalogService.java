package com.aiinterviewer.service;

import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class QuestionCatalogService {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("[a-zA-Z][a-zA-Z0-9+\\-]*");

    private final List<CatalogQuestion> questions = new ArrayList<>();

    @PostConstruct
    void loadCatalog() throws IOException {
        String content = new ClassPathResource("data/interview_questions.txt")
                .getContentAsString(StandardCharsets.UTF_8);

        for (String line : content.split("\\R")) {
            String row = line.trim();
            if (row.isEmpty() || row.startsWith("#")) {
                continue;
            }
            int idx = row.indexOf(':');
            if (idx > 0) {
                questions.add(new CatalogQuestion(row.substring(0, idx).trim(), row.substring(idx + 1).trim()));
            } else {
                questions.add(new CatalogQuestion("General", row));
            }
        }
    }

    public List<String> retrieveQuestions(String query, int topK, List<String> preferredCategories) {
        Set<String> preferred = preferredCategories.stream()
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        Set<String> queryTokens = tokenize(query);

        List<ScoredQuestion> ranked = questions.stream()
                .map(question -> new ScoredQuestion(question, score(question, queryTokens, preferred)))
                .sorted(Comparator.comparingInt(ScoredQuestion::score).reversed()
                        .thenComparing(item -> item.question().text()))
                .toList();

        LinkedHashSet<String> selected = new LinkedHashSet<>();
        for (ScoredQuestion item : ranked) {
            selected.add(item.question().text());
            if (selected.size() >= topK) {
                break;
            }
        }
        return new ArrayList<>(selected);
    }

    private int score(CatalogQuestion question, Set<String> queryTokens, Set<String> preferredCategories) {
        Set<String> questionTokens = tokenize(question.category() + " " + question.text());
        Set<String> overlap = new HashSet<>(questionTokens);
        overlap.retainAll(queryTokens);
        int score = overlap.size() * 4;
        if (preferredCategories.contains(question.category().toLowerCase(Locale.ROOT))) {
            score += 12;
        }
        if (question.text().toLowerCase(Locale.ROOT).contains("trade-off")) {
            score += 1;
        }
        return score;
    }

    private Set<String> tokenize(String text) {
        Matcher matcher = TOKEN_PATTERN.matcher(text == null ? "" : text.toLowerCase(Locale.ROOT));
        Set<String> tokens = new HashSet<>();
        while (matcher.find()) {
            tokens.add(matcher.group());
        }
        return tokens;
    }

    private record CatalogQuestion(String category, String text) {
    }

    private record ScoredQuestion(CatalogQuestion question, int score) {
    }
}
