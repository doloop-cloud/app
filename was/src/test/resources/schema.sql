CREATE TABLE schedules(id BIGINT AUTO_INCREMENT PRIMARY KEY,title VARCHAR(120) NOT NULL,description VARCHAR(1000) DEFAULT '' NOT NULL,event_date DATE NOT NULL,start_time TIME NOT NULL,end_time TIME NOT NULL,status VARCHAR(20) DEFAULT '예정' NOT NULL,source VARCHAR(20) DEFAULT '일반' NOT NULL,external_id VARCHAR(100),owner_id BIGINT, UNIQUE(owner_id,external_id));
CREATE TABLE quests(id BIGINT AUTO_INCREMENT PRIMARY KEY,game VARCHAR(50) NOT NULL,title VARCHAR(120) NOT NULL,owner_id BIGINT);
CREATE TABLE quest_checks(quest_id BIGINT NOT NULL,check_date DATE NOT NULL,PRIMARY KEY(quest_id,check_date),FOREIGN KEY(quest_id) REFERENCES quests(id) ON DELETE CASCADE);
CREATE TABLE channels(channel_id VARCHAR(64) PRIMARY KEY,name VARCHAR(100) NOT NULL);
CREATE TABLE live_now(channel_id VARCHAR(64) PRIMARY KEY,live_title VARCHAR(200) DEFAULT '' NOT NULL,image_url VARCHAR(2048) DEFAULT '' NOT NULL,viewers INT DEFAULT 0 NOT NULL,category VARCHAR(100) DEFAULT '' NOT NULL,checked_at TIMESTAMP NOT NULL);
CREATE TABLE detected_lives(live_id VARCHAR(100) PRIMARY KEY,detected_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP);
CREATE ALIAS DATE_FORMAT FOR "com.petclinic.H2Functions.dateFormat";
CREATE ALIAS TIME_FORMAT FOR "com.petclinic.H2Functions.timeFormat";

CREATE TABLE monitor_coordination (monitor_id INT PRIMARY KEY, status VARCHAR(255) NOT NULL, next_poll_at TIMESTAMP NULL);
INSERT INTO monitor_coordination VALUES (1, '아직 확인 전', NULL);

CREATE TABLE users (id BIGINT AUTO_INCREMENT PRIMARY KEY, username VARCHAR(30) NOT NULL UNIQUE, password_hash VARCHAR(100) NOT NULL);
CREATE TABLE user_channels (user_id BIGINT NOT NULL,channel_id VARCHAR(64) NOT NULL,PRIMARY KEY(user_id,channel_id),FOREIGN KEY(user_id) REFERENCES users(id),FOREIGN KEY(channel_id) REFERENCES channels(channel_id));
