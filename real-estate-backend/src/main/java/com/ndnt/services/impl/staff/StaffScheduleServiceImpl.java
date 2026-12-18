package com.ndnt.services.impl.staff;

import com.ndnt.controlleradvices.exceptions.PropertyProblem;
import com.ndnt.model.dto.staff.StaffScheduling.*;
import com.ndnt.model.entity.*;
import com.ndnt.repositories.*;
import com.ndnt.services.interfaces.staff.StaffScheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.time.temporal.*;
import java.util.*;
import java.util.stream.*;

@Service @RequiredArgsConstructor @Transactional
public class StaffScheduleServiceImpl implements StaffScheduleService {
    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String GMAIL_PATTERN = "[a-z0-9](?:[a-z0-9._%+\\-]{0,63})@gmail\\.com";
    private final StaffScheduleConfigRepository configs;
    private final StaffScheduleWeekRepository weeks;
    private final StaffModerationProfileRepository profiles;
    private final StaffScheduleAuditRepository audits;
    private final UserRepository users;
    @Value("${property.mail.review-inbox:}") private String fallbackEmail;
    private Clock clock = Clock.systemUTC();

    private StaffScheduleConfig lock() {
        var config = configs.lockConfig();
        if (config == null) throw new PropertyProblem(503,"STAFF_SCHEDULE_NOT_READY",
                "Chưa áp dụng migration lịch trực nhân viên.");
        return config;
    }
    private LocalDate today() { return LocalDate.now(clock.withZone(ZONE)); }
    private LocalDate monday(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
    private PropertyProblem invalid(String message) { return PropertyProblem.invalid("schedule",message); }
    private PropertyProblem conflict() {
        return new PropertyProblem(409,"SCHEDULE_CONFLICT","Lịch đã thay đổi. Vui lòng tải lại và xem trước lần nữa.");
    }
    private String actor() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null ? "system" : auth.getName();
    }
    private void admin() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())))
            throw PropertyProblem.forbidden();
    }
    private void audit(String action,String details) {
        var audit = new StaffScheduleAudit();
        audit.setActor(actor()); audit.setAction(action); audit.setDetails(details);
        audits.save(audit);
    }
    private UserEntity user(Integer id) {
        var user = users.findById(id).orElseThrow(() -> new PropertyProblem(404,"NOT_FOUND","Không tìm thấy nhân viên."));
        if (user.getRole() == null || !"ROLE_STAFF".equals(user.getRole().getCode()))
            throw invalid("Tài khoản phải có vai trò nhân viên.");
        return user;
    }
    private StaffModerationProfile moderationProfile(UserEntity user) {
        return profiles.findById(user.getId()).orElseGet(() -> {
            var profile = new StaffModerationProfile();
            String email = user.getEmail() == null ? "" : user.getEmail().strip().toLowerCase(Locale.ROOT);
            boolean hasGmail = email.matches(GMAIL_PATTERN);
            profile.setEmail(hasGmail ? email : "");
            profile.setEnabled(hasGmail);
            return profile;
        });
    }
    private boolean eligible(UserEntity user) {
        return Integer.valueOf(1).equals(user.getStatus()) && user.getRole() != null
                && "ROLE_STAFF".equals(user.getRole().getCode())
                && moderationProfile(user).isEnabled();
    }
    private String name(UserEntity user) {
        return user.getFullname() == null || user.getFullname().isBlank() ? user.getUsername() : user.getFullname();
    }
    private Person person(UserEntity user,StaffScheduleWeek week) {
        var profile = moderationProfile(user);
        long count = week.getAssignments().stream().filter(a -> a.getStaff().getId().equals(user.getId())).count();
        return new Person(user.getId(),name(user),user.getUsername(),profile.getEmail(),
                profile.isEnabled(),Integer.valueOf(1).equals(user.getStatus()),count,
                profile.getVersion() == null ? -1 : profile.getVersion());
    }
    private StaffScheduleWeek fresh(LocalDate start,StaffScheduleConfig config) {
        var week = new StaffScheduleWeek(); week.setWeekStart(start); week.setSource("EMPTY");
        week.setFirstStart(config.getFirstStart()); week.setFirstEnd(config.getFirstEnd());
        week.setSecondStart(config.getSecondStart()); week.setSecondEnd(config.getSecondEnd());
        return week;
    }
    private void cloneAssignments(StaffScheduleWeek source,StaffScheduleWeek target) {
        for (var assignment : source.getAssignments()) {
            if (!eligible(assignment.getStaff())) continue;
            var copy = new StaffShiftAssignment(); copy.setWeek(target); copy.setStaff(assignment.getStaff());
            copy.setShiftNumber(assignment.getShiftNumber());
            copy.setWorkDate(target.getWeekStart().plusDays(ChronoUnit.DAYS.between(source.getWeekStart(),assignment.getWorkDate())));
            target.getAssignments().add(copy);
        }
    }
    private StaffScheduleWeek inherited(LocalDate start,StaffScheduleWeek previous,StaffScheduleConfig config) {
        var result = fresh(start,config);
        result.setSource("INHERITED"); result.setSourceWeek(start.minusWeeks(1));
        var skipped = previous.getAssignments().stream().map(StaffShiftAssignment::getStaff)
                .filter(u -> !eligible(u)).map(UserEntity::getId).distinct().sorted().toList();
        if (!skipped.isEmpty()) result.setInheritanceNote("Không kế thừa nhân viên không đủ điều kiện: "+skipped);
        cloneAssignments(previous,result);
        return result;
    }
    private String snapshot(StaffScheduleWeek week) {
        return week.getWeekStart()+" source="+week.getSource()+" hours="+week.getFirstStart()+"-"+week.getFirstEnd()
                +"/"+week.getSecondStart()+"-"+week.getSecondEnd()+" inheritance="+week.getInheritanceNote()+" assignments="+week.getAssignments().stream()
                .map(a -> a.getWorkDate()+":"+a.getShiftNumber()+":"+a.getStaff().getId()).sorted().toList();
    }
    private StaffScheduleWeek resolve(LocalDate start,boolean persist,StaffScheduleConfig config) {
        var existing = weeks.findByWeekStart(start);
        if (existing.isPresent()) return existing.get();
        var previous = weeks.findFirstByWeekStartBeforeOrderByWeekStartDesc(start).orElse(null);
        if (previous == null) {
            var empty = fresh(start,config);
            if (persist) { weeks.saveAndFlush(empty); audit("INITIAL_EMPTY_WEEK",snapshot(empty)); }
            return empty;
        }
        long gap = ChronoUnit.WEEKS.between(previous.getWeekStart(),start);
        if (gap > 520) throw invalid("Khoảng kế thừa quá 520 tuần. Cần Admin backfill lịch theo từng giai đoạn.");
        if (!persist) {
            return inherited(start,previous,config);
        }
        while (previous.getWeekStart().isBefore(start)) {
            var next = inherited(previous.getWeekStart().plusWeeks(1),previous,config);
            weeks.saveAndFlush(next);
            audit("INHERIT_WEEK","from="+previous.getWeekStart()+"; "+snapshot(next));
            previous = next;
        }
        return previous;
    }
    private StaffScheduleWeek viewWeek(LocalDate date,StaffScheduleConfig config) {
        var start = monday(date);
        return resolve(start,!start.isAfter(monday(today())),config);
    }
    @Override public List<Person> staff(LocalDate week,String query,Boolean enabled) {
        var schedule = viewWeek(week,lock());
        var search = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        return users.findAllByRole_CodeOrderByFullnameAsc("ROLE_STAFF").stream().map(u -> person(u,schedule))
                .filter(p -> enabled == null || p.enabled() == enabled)
                .filter(p -> (p.name()+" "+p.username()+" "+p.email()).toLowerCase(Locale.ROOT).contains(search)).toList();
    }
    @Override public Person person(Integer id,LocalDate week) { return person(user(id),viewWeek(week,lock())); }
    @Override public Week week(LocalDate date) {
        var week = viewWeek(date,lock());
        var shifts = new ArrayList<Shift>();
        var now = ZonedDateTime.now(clock.withZone(ZONE));
        String[] labels = {"Thứ Hai","Thứ Ba","Thứ Tư","Thứ Năm","Thứ Sáu","Thứ Bảy","Chủ nhật"};
        for (int n=1;n<=2;n++) {
            final int number = n;
            var start = n==1 ? week.getFirstStart() : week.getSecondStart();
            var end = n==1 ? week.getFirstEnd() : week.getSecondEnd();
            var cells = new ArrayList<Cell>();
            for (int d=0;d<7;d++) {
                var day = week.getWeekStart().plusDays(d);
                var people = week.getAssignments().stream().filter(a -> a.getWorkDate().equals(day) && a.getShiftNumber()==number)
                        .map(a -> person(a.getStaff(),week)).sorted(Comparator.comparing(Person::name)).toList();
                boolean isToday = day.equals(now.toLocalDate());
                cells.add(new Cell(day,labels[d],isToday,isToday && !now.toLocalTime().isBefore(start) && now.toLocalTime().isBefore(end),people));
            }
            shifts.add(new Shift(n,start,end,cells));
        }
        long inactive = week.getAssignments().stream().filter(a -> !eligible(a.getStaff())).count();
        String warning = week.getAssignments().isEmpty() ? "Tuần chưa có người trực. Tin cần kiểm tra sẽ dùng hộp thư dự phòng." : "";
        if (inactive>0) warning += " Có "+inactive+" phân công không còn đủ điều kiện nhận tin.";
        if (week.getInheritanceNote()!=null) warning += " "+week.getInheritanceNote();
        return new Week(week.getWeekStart(),week.getWeekStart().plusDays(6),week.getSource(),week.getSourceWeek(),
                week.getId()==null,week.getId()==null ? -1 : week.getRevision(),shifts,warning);
    }
    @Override public void profile(Integer id,String email,boolean enabled,long version) {
        admin(); var config = lock(); var staff = user(id);
        email = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (!email.matches(GMAIL_PATTERN)) throw invalid("Nhập địa chỉ Gmail hợp lệ để nhận việc.");
        if (enabled && !Integer.valueOf(1).equals(staff.getStatus())) throw invalid("Không thể bật kiểm duyệt cho tài khoản bị khóa.");
        var profile = profiles.findById(id).orElse(null);
        if ((profile==null ? -1 : profile.getVersion()) != version) throw conflict();
        if (profiles.existsByEmailAndIdNot(email,id)) throw invalid("Gmail đã được dùng bởi nhân viên khác.");
        String before = profile==null ? "unset" : profile.getEmail()+":"+profile.isEnabled();
        if (profile==null) { profile = new StaffModerationProfile(); profile.setUser(staff); }
        profile.setEmail(email); profile.setEnabled(enabled); profiles.saveAndFlush(profile);
        config.setRevision(config.getRevision()+1);
        audit("STAFF_PROFILE","staff="+id+" before="+before+" after="+email+":"+enabled);
    }
    private void validateRange(LocalDate from,LocalDate to,List<Integer> days,List<Integer> shifts) {
        if (from==null || to==null || to.isBefore(from) || ChronoUnit.DAYS.between(from,to)>365)
            throw invalid("Chọn khoảng ngày hợp lệ, tối đa 366 ngày.");
        if (from.isBefore(today())) throw invalid("Không thay đổi lịch quá khứ.");
        if (days==null || days.isEmpty() || days.stream().anyMatch(d -> d<1 || d>7)
                || shifts==null || shifts.isEmpty() || shifts.stream().anyMatch(s -> s<1 || s>2))
            throw invalid("Chọn ít nhất một thứ và một ca hợp lệ.");
    }
    private List<Slot> slots(Integer id,LocalDate from,LocalDate to,List<Integer> days,List<Integer> shifts,StaffScheduleConfig config) {
        validateRange(from,to,days,shifts);
        var slots = new ArrayList<Slot>();
        var now = ZonedDateTime.now(clock.withZone(ZONE));
        for (var date=from;!date.isAfter(to);date=date.plusDays(1)) {
            if (!days.contains(date.getDayOfWeek().getValue())) continue;
            var week = viewWeek(date,config);
            for (int shift : new TreeSet<>(shifts)) {
                var start = shift==1 ? week.getFirstStart() : week.getSecondStart();
                if (!date.atTime(start).isAfter(now.toLocalDateTime())) throw invalid("Không sửa ca đã bắt đầu; hãy chọn ca/ngày tiếp theo.");
                var day = date;
                boolean exists = week.getAssignments().stream().anyMatch(a -> a.getStaff().getId().equals(id) && a.getWorkDate().equals(day) && a.getShiftNumber()==shift);
                slots.add(new Slot(date,shift,exists));
            }
        }
        if (slots.isEmpty()) throw invalid("Không có ngày phù hợp trong khoảng đã chọn.");
        return slots;
    }
    private String versions(List<Slot> slots,StaffScheduleConfig config) {
        var parts = new ArrayList<String>(); parts.add("config="+config.getRevision());
        slots.stream().map(s -> monday(s.date())).distinct().sorted().forEach(start ->
                parts.add(start+"="+weeks.findByWeekStart(start).map(StaffScheduleWeek::getRevision).orElse(-1L)));
        return String.join(";",parts);
    }
    @Override public Preview preview(Integer id,LocalDate from,LocalDate to,List<Integer> days,List<Integer> shifts,boolean remove) {
        admin(); var config=lock(); var staff=user(id);
        if (!remove && !eligible(staff)) throw invalid("Nhân viên cần tài khoản hoạt động và được bật nhận kiểm duyệt.");
        var slots=slots(id,from,to,days,shifts,config);
        return new Preview(id,from,to,List.copyOf(days),List.copyOf(shifts),remove,slots,versions(slots,config));
    }
    @Override public String assign(Preview command) {
        admin(); var config=lock(); var staff=user(command.staffId());
        if (!command.remove() && !eligible(staff)) throw invalid("Nhân viên không đủ điều kiện phân ca.");
        var slots=slots(command.staffId(),command.from(),command.to(),command.days(),command.shifts(),config);
        if (!versions(slots,config).equals(command.versions())) throw conflict();
        int changed=0;
        var grouped=slots.stream().collect(Collectors.groupingBy(s -> monday(s.date()),TreeMap::new,Collectors.toList()));
        for (var entry:grouped.entrySet()) {
            var week=resolve(entry.getKey(),true,config); var before=snapshot(week);
            for (var slot:entry.getValue()) {
                if (command.remove()) {
                    int size=week.getAssignments().size();
                    week.getAssignments().removeIf(a -> a.getStaff().getId().equals(staff.getId()) && a.getWorkDate().equals(slot.date()) && a.getShiftNumber()==slot.shift());
                    changed+=size-week.getAssignments().size();
                } else if (week.getAssignments().stream().noneMatch(a -> a.getStaff().getId().equals(staff.getId())
                        && a.getWorkDate().equals(slot.date()) && a.getShiftNumber()==slot.shift())) {
                    var assignment=new StaffShiftAssignment(); assignment.setWeek(week); assignment.setStaff(staff);
                    assignment.setWorkDate(slot.date()); assignment.setShiftNumber(slot.shift()); week.getAssignments().add(assignment); changed++;
                }
            }
            week.setSource("MANUAL"); week.setSourceWeek(null); week.setRevision(week.getRevision()+1);
            weeks.save(week); audit(command.remove()?"REMOVE_ASSIGNMENTS":"ADD_ASSIGNMENTS","before="+before+" after="+snapshot(week));
        }
        config.setRevision(config.getRevision()+1);
        return "Đã "+(command.remove()?"gỡ ":"thêm ")+changed+" phân công; bỏ qua "+(slots.size()-changed)+" ô không thay đổi.";
    }
    @Override public void copy(LocalDate date,long version,boolean empty) {
        admin(); var config=lock(); var start=monday(date);
        if (!start.isAfter(today())) throw invalid("Chỉ sao chép/để trống toàn tuần chưa bắt đầu. Tuần đang chạy: gỡ từng ca tương lai ở chi tiết nhân viên.");
        var existing=weeks.findByWeekStart(start).orElse(null);
        if ((existing==null ? -1 : existing.getRevision())!=version) throw conflict();
        var before=existing==null ? "unset" : snapshot(existing);
        var target=existing==null ? fresh(start,config) : existing;
        target.getAssignments().clear();
        if (existing!=null) weeks.flush();
        target.setInheritanceNote(null);
        if (empty) { target.setSource("EMPTY"); target.setSourceWeek(null); }
        else {
            var previous=resolve(start.minusWeeks(1),false,config);
            cloneAssignments(previous,target); target.setSource("INHERITED"); target.setSourceWeek(start.minusWeeks(1));
            var skipped=previous.getAssignments().stream().map(StaffShiftAssignment::getStaff)
                    .filter(u -> !eligible(u)).map(UserEntity::getId).distinct().sorted().toList();
            if (!skipped.isEmpty()) target.setInheritanceNote("Không kế thừa nhân viên không đủ điều kiện: "+skipped);
            target.setFirstStart(config.getFirstStart()); target.setFirstEnd(config.getFirstEnd());
            target.setSecondStart(config.getSecondStart()); target.setSecondEnd(config.getSecondEnd());
        }
        target.setRevision(target.getRevision()+1); weeks.save(target); config.setRevision(config.getRevision()+1);
        audit(empty?"EMPTY_WEEK":"COPY_WEEK","before="+before+" after="+snapshot(target));
    }
    @Override public void configure(LocalTime s1,LocalTime e1,LocalTime s2,LocalTime e2,long version) {
        admin(); var config=lock();
        if (config.getVersion()!=version) throw conflict();
        if (s1==null || e1==null || s2==null || e2==null || !s1.isBefore(e1) || !s2.isBefore(e2) || e1.isAfter(s2))
            throw invalid("Hai ca phải đúng thứ tự, không trùng giờ và không qua ngày.");
        String before=config.getFirstStart()+"-"+config.getFirstEnd()+"/"+config.getSecondStart()+"-"+config.getSecondEnd();
        config.setFirstStart(s1); config.setFirstEnd(e1); config.setSecondStart(s2); config.setSecondEnd(e2);
        config.setRevision(config.getRevision()+1);
        audit("CONFIGURE_SHIFTS","before="+before+" after="+s1+"-"+e1+"/"+s2+"-"+e2);
    }
    @Override public Configuration configuration() {
        var c=lock(); return new Configuration(c.getVersion(),c.getFirstStart(),c.getFirstEnd(),c.getSecondStart(),c.getSecondEnd());
    }
    @Override public Duty onDuty(Instant instant) {
        var config=lock(); var now=instant.atZone(ZONE); var week=resolve(monday(now.toLocalDate()),true,config);
        Integer shift=null;
        if (!now.toLocalTime().isBefore(week.getFirstStart()) && now.toLocalTime().isBefore(week.getFirstEnd())) shift=1;
        else if (!now.toLocalTime().isBefore(week.getSecondStart()) && now.toLocalTime().isBefore(week.getSecondEnd())) shift=2;
        final Integer activeShift=shift;
        var recipients=week.getAssignments().stream().filter(a -> Objects.equals(activeShift,a.getShiftNumber()) && a.getWorkDate().equals(now.toLocalDate()))
                .map(StaffShiftAssignment::getStaff).filter(this::eligible)
                .map(u -> new Recipient(u.getId(),name(u),moderationProfile(u).getEmail())).distinct().toList();
        return new Duty(now.toLocalDate(),shift,recipients,recipients.isEmpty()?fallbackEmail:null);
    }
    @Override public void ensureCurrentWeek() { var config=lock(); resolve(monday(today()),true,config); }
}
