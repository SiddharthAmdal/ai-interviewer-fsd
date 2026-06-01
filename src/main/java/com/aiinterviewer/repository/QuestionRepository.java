package com.aiinterviewer.repository;

import com.aiinterviewer.model.Question;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface QuestionRepository extends JpaRepository<Question, Long> {
    long countBySessionId(Long sessionId);

    @Query("""
            select q.questionText
            from Question q
            where q.session.role = :role
              and q.session.difficulty = :difficulty
              and q.session.topic = :topic
            order by q.id desc
            """)
    List<String> findRecentQuestionTexts(String role, String difficulty, String topic);

    List<Question> findBySessionIdOrderByQuestionOrderAscIdAsc(Long sessionId);

    Optional<Question> findBySessionIdAndQuestionOrder(Long sessionId, Integer questionOrder);
}
