package com.ndnt.repositories;
import com.ndnt.model.entity.StaffScheduleWeek;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.Optional;
public interface StaffScheduleWeekRepository extends JpaRepository<StaffScheduleWeek,Long> {
    Optional<StaffScheduleWeek> findByWeekStart(LocalDate start);
    Optional<StaffScheduleWeek> findFirstByWeekStartBeforeOrderByWeekStartDesc(LocalDate start);
}
