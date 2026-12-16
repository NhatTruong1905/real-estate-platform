-- Apply once before deployment; MySQL DDL commits implicitly. Back up first.
CREATE TABLE staff_schedule_config (
    id INT PRIMARY KEY CHECK (id=1), version BIGINT NOT NULL DEFAULT 0,
    revision BIGINT NOT NULL DEFAULT 0,
    first_start TIME NOT NULL, first_end TIME NOT NULL,
    second_start TIME NOT NULL, second_end TIME NOT NULL,
    CHECK (first_start < first_end AND first_end <= second_start AND second_start < second_end)
);
INSERT INTO staff_schedule_config VALUES (1,0,0,'08:00','12:00','13:00','17:00');
CREATE TABLE staff_moderation_profile (
    user_id INT PRIMARY KEY, email VARCHAR(255) NOT NULL UNIQUE,
    enabled BOOLEAN NOT NULL DEFAULT FALSE, version BIGINT NOT NULL DEFAULT 0,
    FOREIGN KEY (user_id) REFERENCES `user`(id)
);
CREATE TABLE staff_schedule_week (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    week_start DATE NOT NULL UNIQUE, source VARCHAR(255) NOT NULL, source_week DATE, inheritance_note TEXT,
    first_start TIME NOT NULL, first_end TIME NOT NULL, second_start TIME NOT NULL, second_end TIME NOT NULL,
    version BIGINT NOT NULL DEFAULT 0, revision BIGINT NOT NULL DEFAULT 0,
    CHECK (WEEKDAY(week_start)=0), CHECK (source IN ('MANUAL','INHERITED','EMPTY')),
    CHECK (first_start < first_end AND first_end <= second_start AND second_start < second_end)
);
CREATE TABLE staff_shift_assignment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    week_id BIGINT NOT NULL, work_date DATE NOT NULL,
    shift_number INT NOT NULL CHECK (shift_number IN (1,2)), staff_id INT NOT NULL,
    UNIQUE (work_date,shift_number,staff_id),
    FOREIGN KEY (week_id) REFERENCES staff_schedule_week(id),
    FOREIGN KEY (staff_id) REFERENCES `user`(id),
    INDEX ix_staff_assignment_week (week_id), INDEX ix_staff_assignment_staff (staff_id,work_date)
);
CREATE TABLE staff_schedule_audit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, occurred_at TIMESTAMP(6) NOT NULL,
    actor VARCHAR(255) NOT NULL, action VARCHAR(255) NOT NULL, details TEXT NOT NULL
);
