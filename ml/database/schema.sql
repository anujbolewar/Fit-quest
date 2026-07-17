-- FitQuest AI Service — Supabase Schema
-- Run this first in the Supabase SQL editor, then run rpc_functions.sql

-- Enable pgvector extension
CREATE EXTENSION IF NOT EXISTS vector;

-- ── Users ─────────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS users (
    id TEXT PRIMARY KEY,
    persona TEXT NOT NULL DEFAULT 'intermediate',
    activity_level TEXT,
    primary_goal TEXT,
    habitual_hour INT DEFAULT 7,
    step_goal INT DEFAULT 8000,
    cold_start_avg INT DEFAULT 4000,
    streak INT DEFAULT 0,
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW()
);

-- ── Daily Steps ───────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS daily_steps (
    id BIGSERIAL PRIMARY KEY,
    user_id TEXT REFERENCES users(id) ON DELETE CASCADE,
    date DATE NOT NULL,
    steps INT NOT NULL DEFAULT 0,
    session_active BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(user_id, date)
);

-- ── Hex History ───────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS hex_history (
    id BIGSERIAL PRIMARY KEY,
    user_id TEXT REFERENCES users(id) ON DELETE CASCADE,
    hex_id TEXT NOT NULL,
    hex_name TEXT,
    entered_at TIMESTAMPTZ DEFAULT NOW()
);

-- ── Trigger Log ───────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS trigger_log (
    id BIGSERIAL PRIMARY KEY,
    user_id TEXT REFERENCES users(id) ON DELETE CASCADE,
    trigger_name TEXT NOT NULL,
    fired_at TIMESTAMPTZ DEFAULT NOW()
);

-- ── Coach Message Log ─────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS coach_message_log (
    id BIGSERIAL PRIMARY KEY,
    user_id TEXT REFERENCES users(id) ON DELETE CASCADE,
    trigger_name TEXT NOT NULL,
    message TEXT NOT NULL,
    persona_used TEXT,
    motivation_style_used TEXT,
    psych_principle_used TEXT,
    delivered BOOLEAN DEFAULT FALSE,
    delivered_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ DEFAULT NOW()
);

-- ── Coach Feedback Log ────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS coach_feedback_log (
    id BIGSERIAL PRIMARY KEY,
    user_id TEXT REFERENCES users(id) ON DELETE CASCADE,
    trigger_name TEXT NOT NULL,
    message TEXT NOT NULL,
    acted BOOLEAN NOT NULL,
    steps_delta INT,
    response_delay_min FLOAT,
    created_at TIMESTAMPTZ DEFAULT NOW()
);

-- ── User Response History (RAG personalization) ───────────────────────────
CREATE TABLE IF NOT EXISTS user_response_history (
    id BIGSERIAL PRIMARY KEY,
    user_id TEXT REFERENCES users(id) ON DELETE CASCADE,
    situation TEXT NOT NULL,
    message TEXT NOT NULL,
    trigger_name TEXT NOT NULL,
    worked BOOLEAN NOT NULL,
    embedding vector(384),
    created_at TIMESTAMPTZ DEFAULT NOW()
);

-- ── Coaching Personas (vector seeded) ────────────────────────────────────
CREATE TABLE IF NOT EXISTS coaching_personas (
    id BIGSERIAL PRIMARY KEY,
    label TEXT UNIQUE NOT NULL,
    description TEXT NOT NULL,
    situation_tags TEXT[],
    embedding vector(384)
);

-- ── Motivation Styles (vector seeded) ────────────────────────────────────
CREATE TABLE IF NOT EXISTS motivation_styles (
    id BIGSERIAL PRIMARY KEY,
    label TEXT UNIQUE NOT NULL,
    description TEXT NOT NULL,
    best_for TEXT[],
    avoid_for TEXT[],
    embedding vector(384)
);

-- ── Psych Guidelines (vector seeded) ─────────────────────────────────────
CREATE TABLE IF NOT EXISTS psych_guidelines (
    id BIGSERIAL PRIMARY KEY,
    principle TEXT UNIQUE NOT NULL,
    description TEXT NOT NULL,
    application TEXT NOT NULL,
    embedding vector(384)
);

-- ── Situation Examples (vector seeded) ───────────────────────────────────
CREATE TABLE IF NOT EXISTS situation_examples (
    id BIGSERIAL PRIMARY KEY,
    situation TEXT NOT NULL,
    message TEXT NOT NULL,
    why TEXT,
    worked BOOLEAN DEFAULT TRUE,
    embedding vector(384)
);

-- ── Indexes for vector search performance ────────────────────────────────
CREATE INDEX IF NOT EXISTS idx_coaching_personas_embedding ON coaching_personas USING ivfflat (embedding vector_cosine_ops);
CREATE INDEX IF NOT EXISTS idx_motivation_styles_embedding ON motivation_styles USING ivfflat (embedding vector_cosine_ops);
CREATE INDEX IF NOT EXISTS idx_psych_guidelines_embedding ON psych_guidelines USING ivfflat (embedding vector_cosine_ops);
CREATE INDEX IF NOT EXISTS idx_situation_examples_embedding ON situation_examples USING ivfflat (embedding vector_cosine_ops);
CREATE INDEX IF NOT EXISTS idx_user_response_history_embedding ON user_response_history USING ivfflat (embedding vector_cosine_ops);
