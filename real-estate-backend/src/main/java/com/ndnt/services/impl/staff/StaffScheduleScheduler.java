package com.ndnt.services.impl.staff;

import com.ndnt.services.interfaces.staff.StaffScheduleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.context.annotation.Configuration;

@Configuration @EnableScheduling @RequiredArgsConstructor @Slf4j
public class StaffScheduleScheduler {
    private final StaffScheduleService schedules;
    @Scheduled(cron="0 0 0 * * MON",zone="Asia/Ho_Chi_Minh")
    public void startWeek() {
        try { schedules.ensureCurrentWeek(); }
        catch (RuntimeException error) { log.error("Cannot prepare staff schedule: {}",error.getClass().getSimpleName()); }
    }
}
