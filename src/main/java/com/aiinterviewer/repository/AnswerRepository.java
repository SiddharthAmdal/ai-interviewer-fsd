package com.aiinterviewer.repository;

import com.aiinterviewer.model.Answer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AnswerRepository extends JpaRepository<Answer, Long> {
    long countByQuestionSessionIdAndScoreIsNotNull(Long sessionId);

    Optional<Answer> findByQuestionId(Long questionId);
}
