-- 새 DB 초기화 또는 백업·승인 후 마이그레이션 전용. 기존 레코드 owner_id는 NULL로 남음.
-- MySQL DDL은 자동 커밋될 수 있습니다. 실행 전 전체 백업·복구를 검증하세요.
CREATE TABLE users (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 username VARCHAR(30) NOT NULL,
 password_hash VARCHAR(100) NOT NULL,
 UNIQUE KEY uq_users_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
ALTER TABLE schedules ADD COLUMN owner_id BIGINT NULL,
 ADD CONSTRAINT fk_schedule_owner FOREIGN KEY (owner_id) REFERENCES users(id);
ALTER TABLE schedules DROP INDEX external_id,
 ADD UNIQUE KEY uq_owner_external (owner_id,external_id), ADD INDEX idx_owner_date (owner_id,event_date,start_time);
ALTER TABLE quests ADD COLUMN owner_id BIGINT NULL,
 ADD CONSTRAINT fk_quest_owner FOREIGN KEY (owner_id) REFERENCES users(id),
 ADD INDEX idx_quest_owner (owner_id);
CREATE TABLE user_channels (
 user_id BIGINT NOT NULL,
 channel_id VARCHAR(64) NOT NULL,
 PRIMARY KEY (user_id,channel_id),
 CONSTRAINT fk_uc_user FOREIGN KEY (user_id) REFERENCES users(id),
 CONSTRAINT fk_uc_channel FOREIGN KEY (channel_id) REFERENCES channels(channel_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
