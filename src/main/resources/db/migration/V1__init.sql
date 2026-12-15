CREATE TABLE IF NOT EXISTS videos (
  id BIGSERIAL PRIMARY KEY,
  title VARCHAR(200) NOT NULL,
  description TEXT,
  genre VARCHAR(50),
  rating DOUBLE PRECISION,
  release_date DATE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_videos_title ON videos (title);
CREATE INDEX IF NOT EXISTS idx_videos_genre ON videos (genre);
CREATE INDEX IF NOT EXISTS idx_videos_rating ON videos (rating);
CREATE INDEX IF NOT EXISTS idx_videos_created_at ON videos (created_at);
