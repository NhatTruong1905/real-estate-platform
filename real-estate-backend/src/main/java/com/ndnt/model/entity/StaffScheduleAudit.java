package com.ndnt.model.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity @Table(name="staff_schedule_audit") @Getter @Setter
public class StaffScheduleAudit {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private Instant occurredAt = Instant.now();
    @Column(nullable=false) private String actor;
    @Column(nullable=false) private String action;
    @Column(nullable=false, columnDefinition="TEXT") private String details;
}
