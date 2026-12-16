package com.ndnt.controllers.admin;

import com.ndnt.model.dto.staff.StaffScheduling.Preview;
import com.ndnt.services.interfaces.staff.StaffScheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.time.*;
import java.util.List;

@Controller @RequiredArgsConstructor
public class StaffScheduleController {
    private final StaffScheduleService schedules;
    private LocalDate selected(LocalDate date) {
        return date==null ? LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")) : date;
    }
    @GetMapping("/admin/staff")
    public String list(@RequestParam(required=false) LocalDate week,@RequestParam(defaultValue="") String q,
                       @RequestParam(required=false) Boolean enabled,Model model) {
        week=selected(week); model.addAttribute("staff",schedules.staff(week,q,enabled));
        model.addAttribute("selectedWeek",week); model.addAttribute("q",q); model.addAttribute("enabled",enabled);
        return "staff/list";
    }
    @GetMapping("/admin/staff/{id}")
    public String detail(@PathVariable Integer id,@RequestParam(required=false) LocalDate week,Model model) {
        week=selected(week); model.addAttribute("person",schedules.person(id,week));
        model.addAttribute("schedule",schedules.week(week)); model.addAttribute("today",selected(null));
        return "staff/detail";
    }
    @PostMapping("/admin/staff/{id}/moderation-profile")
    public String profile(@PathVariable Integer id,@RequestParam String email,@RequestParam(defaultValue="false") boolean enabled,
                          @RequestParam long version,RedirectAttributes flash) {
        schedules.profile(id,email,enabled,version); flash.addFlashAttribute("message","Đã cập nhật thông tin nhận việc.");
        return "redirect:/admin/staff/"+id;
    }
    @PostMapping("/admin/staff/{id}/assignments/preview")
    public String preview(@PathVariable Integer id,@RequestParam LocalDate from,@RequestParam LocalDate to,
                          @RequestParam List<Integer> days,@RequestParam List<Integer> shifts,
                          @RequestParam(defaultValue="false") boolean remove,Model model) {
        model.addAttribute("preview",schedules.preview(id,from,to,days,shifts,remove));
        model.addAttribute("person",schedules.person(id,from)); return "staff/preview";
    }
    @PostMapping("/admin/staff/{id}/assignments")
    public String assign(@PathVariable Integer id,@RequestParam LocalDate from,@RequestParam LocalDate to,
                         @RequestParam List<Integer> days,@RequestParam List<Integer> shifts,
                         @RequestParam(defaultValue="false") boolean remove,@RequestParam String versions,RedirectAttributes flash) {
        var command=new Preview(id,from,to,days,shifts,remove,List.of(),versions);
        flash.addFlashAttribute("message",schedules.assign(command)); return "redirect:/admin/staff/"+id+"?week="+from;
    }
    @GetMapping("/admin/staff-schedule")
    public String timetable(@RequestParam(required=false) LocalDate week,Model model) {
        model.addAttribute("schedule",schedules.week(selected(week)));
        model.addAttribute("configuration",schedules.configuration()); return "staff/schedule";
    }
    @PostMapping("/admin/staff-schedule/copy")
    public String copy(@RequestParam LocalDate week,@RequestParam long version,@RequestParam(defaultValue="false") boolean empty,
                       RedirectAttributes flash) {
        schedules.copy(week,version,empty); flash.addFlashAttribute("message",empty?"Đã để trống tuần được chọn.":"Đã sao chép lịch tuần trước.");
        return "redirect:/admin/staff-schedule?week="+week;
    }
    @PostMapping("/admin/staff-schedule/configure")
    public String configure(@RequestParam LocalTime firstStart,@RequestParam LocalTime firstEnd,
                            @RequestParam LocalTime secondStart,@RequestParam LocalTime secondEnd,
                            @RequestParam long version,RedirectAttributes flash) {
        schedules.configure(firstStart,firstEnd,secondStart,secondEnd,version);
        flash.addFlashAttribute("message","Đã cập nhật giờ mặc định cho tuần mới. Lịch tuần đã lưu giữ nguyên giờ.");
        return "redirect:/admin/staff-schedule";
    }
}
