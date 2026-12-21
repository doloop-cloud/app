-- Current live state per channel, refreshed by the monitor; safe to apply to an existing database.
CREATE TABLE IF NOT EXISTS live_now (
 channel_id VARCHAR(64) NOT NULL PRIMARY KEY,
 live_title VARCHAR(200) NOT NULL DEFAULT '',
 image_url VARCHAR(2048) NOT NULL DEFAULT '',
 viewers INT NOT NULL DEFAULT 0,
 category VARCHAR(100) NOT NULL DEFAULT '',
 checked_at DATETIME NOT NULL
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;
