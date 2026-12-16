package com.ndnt.services.interfaces.staff;

import com.ndnt.model.dto.staff.StaffScheduling.*;
import java.time.*;
import java.util.List;

public interface StaffScheduleService {
    List<Person> staff(LocalDate week,String query,Boolean enabled);
    Person person(Integer id,LocalDate week);
    Week week(LocalDate date);
    void profile(Integer id,String email,boolean enabled,long version);
    Preview preview(Integer id,LocalDate from,LocalDate to,List<Integer> days,List<Integer> shifts,boolean remove);
    String assign(Preview preview);
    void copy(LocalDate week,long version,boolean empty);
    void configure(LocalTime firstStart,LocalTime firstEnd,LocalTime secondStart,LocalTime secondEnd,long version);
    Configuration configuration();
    Duty onDuty(Instant instant);
    void ensureCurrentWeek();
}
