package com.ndnt.model.dto.staff;

import java.time.*;
import java.util.*;

public final class StaffScheduling {
    private StaffScheduling() {}
    public record Person(Integer id, String name, String username, String email,
                         boolean enabled, boolean active, long shifts, long version) {}
    public record Cell(LocalDate date, String label, boolean today, boolean current, List<Person> people) {}
    public record Shift(int number, LocalTime start, LocalTime end, List<Cell> cells) {}
    public record Week(LocalDate start, LocalDate end, String source, LocalDate sourceWeek,
                       boolean preview, long version, List<Shift> shifts, String warning) {}
    public record Slot(LocalDate date,int shift,boolean exists) {}
    public record Preview(Integer staffId,LocalDate from,LocalDate to,List<Integer> days,
                          List<Integer> shifts,boolean remove,List<Slot> slots,String versions) {}
    public record Recipient(Integer staffId,String name,String email) {}
    public record Duty(LocalDate date,Integer shift,List<Recipient> recipients,String fallbackEmail) {}
    public record Configuration(long version,LocalTime firstStart,LocalTime firstEnd,LocalTime secondStart,LocalTime secondEnd) {}
}
