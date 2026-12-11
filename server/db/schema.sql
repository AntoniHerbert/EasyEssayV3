CREATE TYPE explore_content_type AS ENUM ('category_list', 'essay_topic', 'quote', 'template');
CREATE TYPE review_category AS ENUM ('grammar', 'style', 'clarity', 'structure', 'content', 'research');

CREATE TABLE users (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE user_profiles (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    user_id TEXT NOT NULL UNIQUE,
    display_name TEXT NOT NULL,
    bio TEXT,
    avatar TEXT,
    total_essays INT NOT NULL DEFAULT 0,
    total_words INT NOT NULL DEFAULT 0,
    average_score INT NOT NULL DEFAULT 0,
    streak INT NOT NULL DEFAULT 0,
    level INT NOT NULL DEFAULT 1,
    experience INT NOT NULL DEFAULT 0,
    joined_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_active_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX profile_display_name_idx ON user_profiles(display_name);
CREATE INDEX profile_ranking_idx ON user_profiles(total_essays, id);

CREATE TABLE essays (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    title TEXT NOT NULL,
    content TEXT NOT NULL,
    author_id TEXT NOT NULL,
    author_name TEXT NOT NULL,
    word_count INT NOT NULL DEFAULT 0,
    is_public BOOLEAN NOT NULL DEFAULT false,
    essay_type TEXT,
    is_analyzed BOOLEAN NOT NULL DEFAULT false,
    rubric JSONB,
    rubric_name TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    review_count INT NOT NULL DEFAULT 0,
    average_score INT NOT NULL DEFAULT 0
);
CREATE INDEX essay_author_date_idx ON essays(author_id, created_at);
CREATE INDEX essay_public_date_idx ON essays(is_public, created_at);

CREATE TABLE essay_likes (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    essay_id TEXT NOT NULL,
    user_id TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT unique_user_essay_like UNIQUE (user_id, essay_id)
);

CREATE TABLE peer_reviews (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    essay_id TEXT NOT NULL,
    reviewer_id TEXT NOT NULL,
    grammar_score INT NOT NULL DEFAULT 100,
    style_score INT NOT NULL DEFAULT 100,
    clarity_score INT NOT NULL DEFAULT 100,
    structure_score INT NOT NULL DEFAULT 100,
    content_score INT NOT NULL DEFAULT 100,
    research_score INT NOT NULL DEFAULT 100,
    overall_score INT NOT NULL DEFAULT 600,
    rubric_scores JSONB,
    corrections JSONB NOT NULL DEFAULT '[]'::jsonb,
    review_comment TEXT,
    is_submitted BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX review_essay_paging_idx ON peer_reviews(essay_id, created_at);
CREATE UNIQUE INDEX unique_essay_reviewer ON peer_reviews(essay_id, reviewer_id);

CREATE TABLE peer_review_likes (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    review_id TEXT NOT NULL,
    user_id TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE communities (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    code VARCHAR(8) NOT NULL UNIQUE,
    name TEXT NOT NULL,
    description TEXT,
    leader_id TEXT NOT NULL,
    leader_name TEXT NOT NULL,
    member_count INT NOT NULL DEFAULT 1,
    is_public BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE community_members (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    community_id TEXT NOT NULL,
    user_id TEXT NOT NULL,
    username TEXT NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'member',
    joined_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE community_topics (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    community_id TEXT NOT NULL,
    title TEXT NOT NULL,
    description TEXT,
    created_by_id TEXT NOT NULL,
    created_by_name TEXT NOT NULL,
    deadline TIMESTAMPTZ,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE topic_submissions (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    essay_id TEXT NOT NULL,
    user_id TEXT NOT NULL,
    username TEXT NOT NULL,
    source VARCHAR(20) NOT NULL DEFAULT 'community',
    topic_id TEXT,
    explore_content_id TEXT,
    is_reviewed BOOLEAN NOT NULL DEFAULT false,
    reviewed_by_id TEXT,
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE join_requests (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    community_id TEXT NOT NULL,
    user_id TEXT NOT NULL,
    username TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'pending',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    responded_at TIMESTAMPTZ,
    responded_by_id TEXT
);

CREATE TABLE explore_items (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    type explore_content_type NOT NULL,
    title TEXT NOT NULL,
    subtitle TEXT,
    author_id TEXT NOT NULL,
    author_name TEXT NOT NULL,
    payload JSONB NOT NULL,
    likes_count INT NOT NULL DEFAULT 0,
    saves_count INT NOT NULL DEFAULT 0,
    is_featured BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    language VARCHAR(10) DEFAULT 'pt'
);

CREATE TABLE explore_likes (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    explore_item_id TEXT NOT NULL,
    user_id TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE explore_saves (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    explore_item_id TEXT NOT NULL,
    user_id TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE inspirations (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    title TEXT NOT NULL,
    author TEXT NOT NULL,
    content TEXT NOT NULL,
    category VARCHAR(50) NOT NULL,
    type VARCHAR(20) NOT NULL,
    source TEXT,
    tags TEXT[] DEFAULT '{}',
    difficulty VARCHAR(20) NOT NULL DEFAULT 'intermediate',
    word_count INT NOT NULL DEFAULT 0,
    read_time INT NOT NULL DEFAULT 5,
    is_public BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE friendships (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    requester_id TEXT NOT NULL,
    addressee_id TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'pending',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE user_messages (
    id TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text,
    from_user_id TEXT NOT NULL,
    to_user_id TEXT NOT NULL,
    message TEXT NOT NULL,
    type VARCHAR(20) NOT NULL DEFAULT 'text',
    related_essay_id TEXT,
    is_read BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
