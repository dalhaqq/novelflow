-- V2__create_read_model.sql
-- Read-side projections for CQRS query bus

CREATE TABLE IF NOT EXISTS novel_view (
    id            UUID PRIMARY KEY,
    title         VARCHAR(255),
    genre         VARCHAR(50),
    status        VARCHAR(20),
    author_id     UUID,
    chapter_count INT DEFAULT 0,
    created_at    TIMESTAMPTZ,
    updated_at    TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS character_view (
    id           UUID PRIMARY KEY,
    novel_id     UUID NOT NULL REFERENCES novel_view(id),
    name         VARCHAR(100),
    traits       TEXT[],
    backstory    TEXT,
    speech_style VARCHAR(100),
    is_alive     BOOLEAN DEFAULT true,
    created_at   TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS chapter_view (
    id            UUID PRIMARY KEY,
    novel_id      UUID NOT NULL REFERENCES novel_view(id),
    order_index   INT,
    title         VARCHAR(255),
    content       TEXT,
    status        VARCHAR(20),
    summary       TEXT,
    is_summarized BOOLEAN DEFAULT false,
    created_at    TIMESTAMPTZ,
    updated_at    TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS scene_character_view (
    chapter_id     UUID NOT NULL REFERENCES chapter_view(id),
    character_id   UUID NOT NULL REFERENCES character_view(id),
    is_flashback   BOOLEAN DEFAULT false,
    PRIMARY KEY (chapter_id, character_id)
);

CREATE TABLE IF NOT EXISTS novel_summary_view (
    id            UUID PRIMARY KEY,
    novel_id      UUID NOT NULL REFERENCES novel_view(id),
    from_chapter  INT,
    to_chapter    INT,
    summary_text  TEXT,
    created_at    TIMESTAMPTZ
);
