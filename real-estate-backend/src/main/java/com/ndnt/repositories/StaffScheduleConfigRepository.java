package com.ndnt.repositories;
import com.ndnt.model.entity.StaffScheduleConfig;
import org.springframework.data.jpa.repository.*;
import jakarta.persistence.LockModeType;
public interface StaffScheduleConfigRepository extends JpaRepository<StaffScheduleConfig,Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from StaffScheduleConfig c where c.id=1")
    StaffScheduleConfig lockConfig();
}
