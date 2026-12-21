-- Run after backup; does not change existing application tables.
CREATE TABLE IF NOT EXISTS monitor_coordination (
 monitor_id INT NOT NULL PRIMARY KEY,
 status VARCHAR(255) NOT NULL,
 next_poll_at DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;
INSERT INTO monitor_coordination (monitor_id,status,next_poll_at)
 SELECT 1,'아직 확인 전',NULL
 WHERE NOT EXISTS (SELECT 1 FROM monitor_coordination WHERE monitor_id=1);
