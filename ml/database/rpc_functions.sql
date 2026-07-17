-- ============================================================
-- Supabase RPC functions for vector similarity search.
-- Run in Supabase SQL editor after schema.sql.
-- These are called by supabase_client.py search functions.
-- ============================================================

CREATE OR REPLACE FUNCTION match_personas(
    query_embedding vector(384),
    match_count int DEFAULT 1
)
RETURNS TABLE (
    id int, label text, description text, situation_tags text[], similarity float
)
LANGUAGE sql STABLE AS $$
    SELECT id, label, description, situation_tags,
           1 - (embedding <=> query_embedding) AS similarity
    FROM coaching_personas
    ORDER BY embedding <=> query_embedding
    LIMIT match_count;
$$;


CREATE OR REPLACE FUNCTION match_motivation_styles(
    query_embedding vector(384),
    match_count int DEFAULT 2
)
RETURNS TABLE (
    id int, label text, description text, best_for text[], avoid_for text[], similarity float
)
LANGUAGE sql STABLE AS $$
    SELECT id, label, description, best_for, avoid_for,
           1 - (embedding <=> query_embedding) AS similarity
    FROM motivation_styles
    ORDER BY embedding <=> query_embedding
    LIMIT match_count;
$$;


CREATE OR REPLACE FUNCTION match_psych_guidelines(
    query_embedding vector(384),
    match_count int DEFAULT 2
)
RETURNS TABLE (
    id int, principle text, description text, application text, similarity float
)
LANGUAGE sql STABLE AS $$
    SELECT id, principle, description, application,
           1 - (embedding <=> query_embedding) AS similarity
    FROM psych_guidelines
    ORDER BY embedding <=> query_embedding
    LIMIT match_count;
$$;


CREATE OR REPLACE FUNCTION match_situation_examples(
    query_embedding vector(384),
    match_count int DEFAULT 2
)
RETURNS TABLE (
    id int, situation text, message text, why text, worked bool, similarity float
)
LANGUAGE sql STABLE AS $$
    SELECT id, situation, message, why, worked,
           1 - (embedding <=> query_embedding) AS similarity
    FROM situation_examples
    WHERE worked = true
    ORDER BY embedding <=> query_embedding
    LIMIT match_count;
$$;


CREATE OR REPLACE FUNCTION match_user_history(
    query_embedding vector(384),
    target_user_id uuid,
    match_count int DEFAULT 2
)
RETURNS TABLE (
    id int, situation text, message text, trigger_name text, worked bool, similarity float
)
LANGUAGE sql STABLE AS $$
    SELECT id, situation, message, trigger_name, worked,
           1 - (embedding <=> query_embedding) AS similarity
    FROM user_response_history
    WHERE user_id = target_user_id
      AND worked = true
    ORDER BY embedding <=> query_embedding
    LIMIT match_count;
$$;
