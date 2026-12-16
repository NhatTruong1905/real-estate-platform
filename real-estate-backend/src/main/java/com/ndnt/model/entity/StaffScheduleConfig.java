package com.ndnt.model.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalTime;

@Entity @Table(name="staff_schedule_config") @Getter @Setter
public class StaffScheduleConfig {
    @Id private Integer id = 1;
    @Version private Long version;
    @Column(nullable=false) private long revision;
    @Column(nullable=false) private LocalTime firstStart = LocalTime.of(8,0);
    @Column(nullable=false) private LocalTime firstEnd = LocalTime.of(12,0);
    @Column(nullable=false) private LocalTime secondStart = LocalTime.of(13,0);
    @Column(nullable=false) private LocalTime secondEnd = LocalTime.of(17,0);
}
