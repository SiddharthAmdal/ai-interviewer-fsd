CREATE DATABASE IF NOT EXISTS ai_interviewer;
USE ai_interviewer;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL
);

CREATE TABLE IF NOT EXISTS interview_sessions (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    role VARCHAR(255) NOT NULL,
    difficulty VARCHAR(100) NOT NULL,
    topic VARCHAR(100) NOT NULL,
    role_mode VARCHAR(255),
    target_level VARCHAR(255),
    interviewer_tone VARCHAR(255),
    interviewer_persona VARCHAR(255),
    question_count INT,
    current_question_index INT DEFAULT 0,
    completed BOOLEAN DEFAULT FALSE,
    analysis_focus TEXT,
    resume_text LONGTEXT,
    job_description_text LONGTEXT,
    detected_skills TEXT,
    benchmark_percentile INT,
    benchmark_band VARCHAR(255),
    hiring_decision VARCHAR(255),
    hiring_rationale LONGTEXT,
    hiring_evidence LONGTEXT,
    debrief_report LONGTEXT,
    created_at DATETIME NOT NULL,
    total_score DOUBLE DEFAULT 0.0,
    CONSTRAINT fk_session_user FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS questions (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    session_id BIGINT NOT NULL,
    question_text TEXT NOT NULL,
    question_order INT,
    source VARCHAR(255),
    reference_answer LONGTEXT,
    interviewer_reply LONGTEXT,
    CONSTRAINT fk_question_session FOREIGN KEY (session_id) REFERENCES interview_sessions(id)
);

CREATE TABLE IF NOT EXISTS answers (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    question_id BIGINT NOT NULL UNIQUE,
    answer_text TEXT NOT NULL,
    feedback TEXT,
    strengths LONGTEXT,
    improvements LONGTEXT,
    competencies_json TEXT,
    evidence_json TEXT,
    score DOUBLE NOT NULL,
    CONSTRAINT fk_answer_question FOREIGN KEY (question_id) REFERENCES questions(id)
);
