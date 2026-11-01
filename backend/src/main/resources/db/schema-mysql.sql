CREATE TABLE question_papers (
    id BINARY(16) PRIMARY KEY,
    paper_name VARCHAR(180) NOT NULL,
    subject VARCHAR(120) NOT NULL,
    analyzed_at TIMESTAMP NOT NULL
);

CREATE TABLE questions (
    id BINARY(16) PRIMARY KEY,
    analysis_id BINARY(16) NOT NULL,
    question_number INT NOT NULL,
    text VARCHAR(4000) NOT NULL,
    marks DOUBLE NULL,
    bloom_level VARCHAR(20) NOT NULL,
    difficulty VARCHAR(10) NOT NULL,
    complexity_score INT NOT NULL,
    explanation VARCHAR(1000),
    review_recommended BOOLEAN NOT NULL DEFAULT FALSE,
    reviewed_bloom_level VARCHAR(20),
    reviewed_difficulty VARCHAR(10),
    CONSTRAINT fk_questions_paper FOREIGN KEY (analysis_id) REFERENCES question_papers(id) ON DELETE CASCADE
);
