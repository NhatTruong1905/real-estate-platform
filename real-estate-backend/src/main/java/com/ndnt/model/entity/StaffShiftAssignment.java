package com.ndnt.model.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;

@Entity @Table(name="staff_shift_assignment", uniqueConstraints=@UniqueConstraint(columnNames={"work_date","shift_number","staff_id"}))
@Getter @Setter
public class StaffShiftAssignment {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="week_id") private StaffScheduleWeek week;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="staff_id") private UserEntity staff;
    @Column(name="work_date", nullable=false) private LocalDate workDate;
    @Column(name="shift_number", nullable=false) private int shiftNumber;
}
