-- V3: Phase 4 features — geo-verification anomalies, photo likes, streaks, and DESIGN.md color alignment

-- 1. Check-in coordinates and verification flag on user_point_progress
ALTER TABLE user_point_progress
    ADD COLUMN IF NOT EXISTS check_in_latitude NUMERIC(10, 8),
    ADD COLUMN IF NOT EXISTS check_in_longitude NUMERIC(11, 8),
    ADD COLUMN IF NOT EXISTS check_in_accuracy_meters DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS geo_verified BOOLEAN NOT NULL DEFAULT FALSE;

-- 2. Teleportation & out-of-radius anomaly log
CREATE TABLE geo_anomalies (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    point_id VARCHAR(36) NOT NULL REFERENCES poi(id) ON DELETE CASCADE,
    prev_point_id VARCHAR(36) REFERENCES poi(id) ON DELETE SET NULL,
    prev_lat DOUBLE PRECISION,
    prev_lon DOUBLE PRECISION,
    prev_visited_at TIMESTAMP,
    curr_lat DOUBLE PRECISION NOT NULL,
    curr_lon DOUBLE PRECISION NOT NULL,
    distance_to_point_meters DOUBLE PRECISION NOT NULL,
    distance_from_prev_meters DOUBLE PRECISION,
    elapsed_seconds BIGINT,
    speed_mps DOUBLE PRECISION,
    anomaly_type VARCHAR(32) NOT NULL CHECK (anomaly_type IN ('OUT_OF_RADIUS', 'TELEPORT_SUSPECTED')),
    details TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_geo_anomalies_user_created ON geo_anomalies (user_id, created_at DESC);
CREATE INDEX idx_geo_anomalies_type ON geo_anomalies (anomaly_type);

-- 3. Public photo likes
CREATE TABLE photo_likes (
    photo_id VARCHAR(36) NOT NULL REFERENCES user_photos(id) ON DELETE CASCADE,
    user_id VARCHAR(36) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (photo_id, user_id)
);

CREATE INDEX idx_photo_likes_user ON photo_likes (user_id);

-- 4. Activity streaks on users
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS streak_days INTEGER NOT NULL DEFAULT 1 CHECK (streak_days >= 1),
    ADD COLUMN IF NOT EXISTS longest_streak_days INTEGER NOT NULL DEFAULT 1 CHECK (longest_streak_days >= 1),
    ADD COLUMN IF NOT EXISTS last_streak_date DATE;

-- 5. Align quest hex colors in collections with docs/design/DESIGN.md
UPDATE collections
SET color = CASE id
    WHEN 'architecture' THEN '#FF9898'
    WHEN 'literature'   THEN '#DDA8FF'
    WHEN 'memory'       THEN '#8B0000'
    WHEN 'music'        THEN '#FFD188'
    WHEN 'parks'        THEN '#A8FFA6'
    WHEN 'street_art'   THEN '#4B0082'
    ELSE color
END
WHERE id IN ('architecture', 'literature', 'memory', 'music', 'parks', 'street_art');
