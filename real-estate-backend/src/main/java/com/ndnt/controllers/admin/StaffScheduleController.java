package com.ndnt.controllers.admin;

import com.ndnt.model.dto.staff.StaffScheduling.Preview;
import com.ndnt.services.interfaces.staff.StaffScheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class StaffScheduleController {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final StaffScheduleService schedules;

    private LocalDate selectedWeek(LocalDate date) {
        LocalDate selected = date == null ? LocalDate.now(ZONE) : date;
        return selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    @GetMapping("/staff")
    public String list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) Boolean enabled,
            Model model) {
        LocalDate start = selectedWeek(week);
        var staff = schedules.staff(start, q, enabled);
        model.addAttribute("staff", staff);
        model.addAttribute("readyCount", staff.stream().filter(p -> p.active() && p.enabled()).count());
        model.addAttribute("selectedWeek", start);
        model.addAttribute("q", q);
        model.addAttribute("enabled", enabled);
        return "staff/list";
    }

    @GetMapping("/staff/{id}")
    public String detail(
            @PathVariable Integer id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            Model model) {
        LocalDate start = selectedWeek(week);
        model.addAttribute("person", schedules.person(id, start));
        model.addAttribute("schedule", schedules.week(start));
        model.addAttribute("today", LocalDate.now(ZONE));
        model.addAttribute("assignmentStart", start.isAfter(LocalDate.now(ZONE)) ? start : LocalDate.now(ZONE).plusDays(1));
        model.addAttribute("selectedWeek", start);
        return "staff/detail";
    }

    @PostMapping("/staff/{id}/moderation-profile")
    public String profile(
            @PathVariable Integer id,
            @RequestParam String email,
            @RequestParam(defaultValue = "false") boolean enabled,
            @RequestParam long version,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            RedirectAttributes flash) {
        schedules.profile(id, email, enabled, version);
        flash.addFlashAttribute("message", "Đã cập nhật thông tin nhận việc.");
        flash.addAttribute("week", selectedWeek(week).toString());
        return "redirect:/admin/staff/" + id;
    }

    @PostMapping("/staff/{id}/assignments/preview")
    public String preview(
            @PathVariable Integer id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam List<Integer> days,
            @RequestParam List<Integer> shifts,
            @RequestParam(defaultValue = "false") boolean remove,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            Model model) {
        model.addAttribute("preview", schedules.preview(id, from, to, days, shifts, remove));
        model.addAttribute("person", schedules.person(id, from));
        model.addAttribute("selectedWeek", selectedWeek(week == null ? from : week));
        return "staff/preview";
    }

    @PostMapping("/staff/{id}/assignments")
    public String assign(
            @PathVariable Integer id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam List<Integer> days,
            @RequestParam List<Integer> shifts,
            @RequestParam(defaultValue = "false") boolean remove,
            @RequestParam String versions,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            RedirectAttributes flash) {
        var command = new Preview(id, from, to, days, shifts, remove, List.of(), versions);
        flash.addFlashAttribute("message", schedules.assign(command));
        flash.addAttribute("week", selectedWeek(week == null ? from : week).toString());
        return "redirect:/admin/staff/" + id;
    }

    @GetMapping("/staff-schedule")
    public String timetable(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            Model model, Authentication authentication) {
        var schedule = schedules.week(selectedWeek(week));
        var cells = schedule.shifts().stream().flatMap(s -> s.cells().stream()).toList();
        boolean isAdmin = authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        model.addAttribute("schedule", schedule);
        model.addAttribute("isAdmin", isAdmin);
        model.addAttribute("replaceable", schedule.start().isAfter(LocalDate.now(ZONE)));
        model.addAttribute("coveredSlots", cells.stream().filter(c -> c.people().stream().anyMatch(p -> p.active() && p.enabled())).count());
        model.addAttribute("assignmentCount", cells.stream().mapToLong(c -> c.people().size()).sum());
        model.addAttribute("ownShifts", cells.stream().filter(c -> c.people().stream().anyMatch(p -> p.username().equals(authentication.getName()))).count());
        if (isAdmin) model.addAttribute("configuration", schedules.configuration());
        return "staff/schedule";
    }

    @PostMapping("/staff-schedule/copy")
    public String copy(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            @RequestParam long version,
            @RequestParam(defaultValue = "false") boolean empty,
            RedirectAttributes flash) {
        schedules.copy(week, version, empty);
        flash.addFlashAttribute("message", empty ? "Đã để trống tuần được chọn." : "Đã sao chép lịch tuần trước.");
        flash.addAttribute("week", selectedWeek(week).toString());
        return "redirect:/admin/staff-schedule";
    }

    @PostMapping("/staff-schedule/configure")
    public String configure(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime firstStart,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime firstEnd,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime secondStart,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime secondEnd,
            @RequestParam long version,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            RedirectAttributes flash) {
        schedules.configure(firstStart, firstEnd, secondStart, secondEnd, version);
        flash.addFlashAttribute("message", "Đã cập nhật giờ mặc định cho tuần mới. Lịch tuần đã lưu giữ nguyên giờ.");
        flash.addAttribute("week", selectedWeek(week).toString());
        return "redirect:/admin/staff-schedule";
    }
}
