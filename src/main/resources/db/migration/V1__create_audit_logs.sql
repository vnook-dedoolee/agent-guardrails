-- Создание таблицы аудита
CREATE TABLE audit_logs (
    id UUID PRIMARY KEY,
    agent_id VARCHAR(255) NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    action TEXT NOT NULL,
    category VARCHAR(50) NOT NULL,
    details JSONB,
    risk_score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_audit_logs_agent ON audit_logs(agent_id);
CREATE INDEX idx_audit_logs_created ON audit_logs(created_at);
CREATE INDEX idx_audit_logs_risk ON audit_logs(risk_score);
