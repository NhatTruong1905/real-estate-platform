package com.ndnt.model.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.*;
import java.util.*;

@Entity @Table(name="staff_schedule_week", uniqueConstraints=@UniqueConstraint(columnNames="week_start"))
@Getter @Setter
public class StaffScheduleWeek {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="week_start", nullable=false) private LocalDate weekStart;
    @Column(nullable=false) private String source;
    private LocalDate sourceWeek;
    @Column(columnDefinition="TEXT") private String inheritanceNote;
    @Column(nullable=false) private LocalTime firstStart;
    @Column(nullable=false) private LocalTime firstEnd;
    @Column(nullable=false) private LocalTime secondStart;
    @Column(nullable=false) private LocalTime secondEnd;
    @Version private Long version;
    // Incremented even when only child assignments change, for optimistic form checks.
    @Column(nullable=false) private long revision;
    @OneToMany(mappedBy="week", cascade=CascadeType.ALL, orphanRemoval=true)
    private List<StaffShiftAssignment> assignments = new ArrayList<>();
}
