-- V1: Initial PostgreSQL + PostGIS hybrid schema for MyVoronesh (ksu)
-- Migrated from MySQL/MariaDB (database/MyVoronesh.sql):
--   - tinyint(1) -> BOOLEAN
--   - MySQL ENUM -> VARCHAR with CHECK constraints
--   - Removed unused MySQL stored procedures (sp_update_quest_progress, sp_visit_point)
--     and views (v_leaderboard, v_quest_stats, v_user_full_stats)
--   - Removed ON UPDATE current_timestamp() bug on user_sessions.expires_at
--   - Hybrid POI/Collections model (poi + collections + collection_poi) with PostGIS geography(Point, 4326)

CREATE EXTENSION IF NOT EXISTS postgis;

-- 1. Users (with role separation USER / ADMIN)
CREATE TABLE users (
    id VARCHAR(36) PRIMARY KEY,
    login VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    email VARCHAR(100),
    name VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
    birth_date DATE,
    avatar_url VARCHAR(255),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_login_at TIMESTAMP
);

CREATE INDEX idx_users_email ON users (email) WHERE email IS NOT NULL;
CREATE INDEX idx_users_role ON users (role);

-- 2. User refresh token sessions (hashed refresh tokens, fixed expires_at)
CREATE TABLE user_sessions (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    refresh_token_hash VARCHAR(128) NOT NULL UNIQUE,
    device_info VARCHAR(255),
    ip_address VARCHAR(45),
    expires_at TIMESTAMP NOT NULL,
    revoked_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_user_sessions_user ON user_sessions (user_id);
CREATE INDEX idx_user_sessions_expires ON user_sessions (expires_at);

-- 3. Password reset tokens (one-time tokens with TTL)
CREATE TABLE password_reset_tokens (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    expires_at TIMESTAMP NOT NULL,
    used_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_password_reset_tokens_user ON password_reset_tokens (user_id);
CREATE INDEX idx_password_reset_tokens_expires ON password_reset_tokens (expires_at);

-- 4. Thematic collections / quests
CREATE TABLE collections (
    id VARCHAR(50) PRIMARY KEY,
    title VARCHAR(100) NOT NULL,
    description TEXT,
    image_url VARCHAR(255),
    icon_url VARCHAR(255),
    color VARCHAR(7) NOT NULL DEFAULT '#FFD54F',
    difficulty VARCHAR(10) NOT NULL DEFAULT 'medium' CHECK (difficulty IN ('easy', 'medium', 'hard')),
    estimated_time_minutes INTEGER NOT NULL DEFAULT 60,
    order_index INTEGER NOT NULL DEFAULT 0,
    is_quest BOOLEAN NOT NULL DEFAULT TRUE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_collections_active_order ON collections (is_active, order_index);

-- 5. Independent Points of Interest (POI) with PostGIS geography(Point, 4326)
CREATE TABLE poi (
    id VARCHAR(36) PRIMARY KEY,
    title VARCHAR(150) NOT NULL,
    description TEXT NOT NULL,
    short_description VARCHAR(255),
    latitude NUMERIC(10, 8) NOT NULL,
    longitude NUMERIC(11, 8) NOT NULL,
    location geography(Point, 4326) NOT NULL,
    address VARCHAR(255),
    image_url VARCHAR(255),
    audio_url VARCHAR(255),
    visit_duration_min INTEGER NOT NULL DEFAULT 30 CHECK (visit_duration_min >= 0),
    points_reward INTEGER NOT NULL DEFAULT 10 CHECK (points_reward >= 0),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_poi_location_gist ON poi USING GIST (location);
CREATE INDEX idx_poi_lat_lon ON poi (latitude, longitude);
CREATE INDEX idx_poi_active ON poi (is_active);

-- 6. Collection-to-POI M:N relation with ordering
CREATE TABLE collection_poi (
    collection_id VARCHAR(50) NOT NULL REFERENCES collections(id) ON DELETE CASCADE ON UPDATE CASCADE,
    poi_id VARCHAR(36) NOT NULL REFERENCES poi(id) ON DELETE CASCADE ON UPDATE CASCADE,
    order_index INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (collection_id, poi_id)
);

CREATE INDEX idx_collection_poi_poi ON collection_poi (poi_id);
CREATE INDEX idx_collection_poi_order ON collection_poi (collection_id, order_index);

-- 7. Tags for content-based recommendations & filtering
CREATE TABLE tags (
    id VARCHAR(50) PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    slug VARCHAR(50) NOT NULL UNIQUE,
    category VARCHAR(50),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 8. POI-to-Tag M:N relation
CREATE TABLE poi_tags (
    poi_id VARCHAR(36) NOT NULL REFERENCES poi(id) ON DELETE CASCADE,
    tag_id VARCHAR(50) NOT NULL REFERENCES tags(id) ON DELETE CASCADE,
    PRIMARY KEY (poi_id, tag_id)
);

CREATE INDEX idx_poi_tags_tag ON poi_tags (tag_id);

-- 9. User onboarding interests (cold-start preferences)
CREATE TABLE user_interests (
    user_id VARCHAR(36) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    tag_id VARCHAR(50) NOT NULL REFERENCES tags(id) ON DELETE CASCADE,
    weight DOUBLE PRECISION NOT NULL DEFAULT 1.0 CHECK (weight > 0),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, tag_id)
);

-- 10. POI views (analytics for CMS & recommender)
CREATE TABLE poi_views (
    id VARCHAR(36) PRIMARY KEY,
    poi_id VARCHAR(36) NOT NULL REFERENCES poi(id) ON DELETE CASCADE,
    user_id VARCHAR(36) REFERENCES users(id) ON DELETE SET NULL,
    viewed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_poi_views_poi ON poi_views (poi_id);
CREATE INDEX idx_poi_views_user ON poi_views (user_id);
CREATE INDEX idx_poi_views_viewed_at ON poi_views (viewed_at);

-- 11. User favorite POIs
CREATE TABLE favorites (
    user_id VARCHAR(36) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    poi_id VARCHAR(36) NOT NULL REFERENCES poi(id) ON DELETE CASCADE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, poi_id)
);

CREATE INDEX idx_favorites_poi ON favorites (poi_id);

-- 12. Saved TSP walking routes
CREATE TABLE saved_routes (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(150) NOT NULL,
    poi_ids JSONB NOT NULL,
    total_distance_meters DOUBLE PRECISION NOT NULL DEFAULT 0 CHECK (total_distance_meters >= 0),
    algorithm VARCHAR(32) NOT NULL DEFAULT '2-opt',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_saved_routes_user ON saved_routes (user_id);

-- 13. User point visit progress & ratings
CREATE TABLE user_point_progress (
    user_id VARCHAR(36) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    point_id VARCHAR(36) NOT NULL REFERENCES poi(id) ON DELETE CASCADE,
    visited BOOLEAN NOT NULL DEFAULT FALSE,
    visited_at TIMESTAMP,
    rating SMALLINT CHECK (rating IS NULL OR (rating >= 1 AND rating <= 5)),
    notes TEXT,
    PRIMARY KEY (user_id, point_id)
);

CREATE INDEX idx_user_point_progress_point ON user_point_progress (point_id);
CREATE INDEX idx_user_point_progress_visited ON user_point_progress (user_id, visited);

-- 14. User quest/collection progress
CREATE TABLE user_quest_progress (
    user_id VARCHAR(36) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    quest_id VARCHAR(50) NOT NULL REFERENCES collections(id) ON DELETE CASCADE,
    is_selected BOOLEAN NOT NULL DEFAULT FALSE,
    is_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    completed_points INTEGER NOT NULL DEFAULT 0 CHECK (completed_points >= 0),
    total_points_earned INTEGER NOT NULL DEFAULT 0 CHECK (total_points_earned >= 0),
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    last_activity_at TIMESTAMP,
    PRIMARY KEY (user_id, quest_id)
);

CREATE INDEX idx_user_quest_progress_quest ON user_quest_progress (quest_id);
CREATE INDEX idx_user_quest_progress_selected ON user_quest_progress (user_id, is_selected);
CREATE INDEX idx_user_quest_progress_enabled ON user_quest_progress (user_id, is_enabled);

-- 15. User uploaded photos
CREATE TABLE user_photos (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    point_id VARCHAR(36) NOT NULL REFERENCES poi(id) ON DELETE CASCADE,
    photo_url VARCHAR(255) NOT NULL,
    thumbnail_url VARCHAR(255),
    description TEXT,
    is_public BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_user_photos_user ON user_photos (user_id);
CREATE INDEX idx_user_photos_point ON user_photos (point_id);
CREATE INDEX idx_user_photos_created ON user_photos (created_at);
CREATE INDEX idx_user_photos_url ON user_photos (photo_url);

-- 16. Achievements catalog
CREATE TABLE achievements (
    id VARCHAR(50) PRIMARY KEY,
    title VARCHAR(100) NOT NULL,
    description TEXT,
    icon_url VARCHAR(255),
    points_required INTEGER NOT NULL DEFAULT 0,
    quests_required INTEGER NOT NULL DEFAULT 0,
    points_reward INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 17. Earned user achievements
CREATE TABLE user_achievements (
    user_id VARCHAR(36) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    achievement_id VARCHAR(50) NOT NULL REFERENCES achievements(id) ON DELETE CASCADE,
    earned_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, achievement_id)
);

CREATE INDEX idx_user_achievements_achievement ON user_achievements (achievement_id);
