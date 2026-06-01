package com.aiinterviewer.repository;

import com.aiinterviewer.model.InterviewSession;
import com.aiinterviewer.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InterviewSessionRepository extends JpaRepository<InterviewSession, Long> {
    List<InterviewSession> findByUserOrderByIdDesc(User user);

    Optional<InterviewSession> findFirstByUserOrderByIdDesc(User user);
}
