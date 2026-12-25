package com.ndnt.services.impl.staff;

import com.ndnt.controlleradvices.exceptions.PropertyProblem;
import com.ndnt.model.entity.*;
import com.ndnt.repositories.*;
import com.ndnt.services.interfaces.staff.StaffScheduleService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.config.location=classpath:test.properties",
        "spring.datasource.url=jdbc:h2:mem:staffschedule;MODE=MYSQL;NON_KEYWORDS=USER;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=15000",
        "property.mail.review-inbox=backup@example.com"})
class StaffSchedulingIntegrationTest {
    @Autowired StaffScheduleService service;
    @Autowired StaffScheduleConfigRepository configs;
    @Autowired StaffScheduleWeekRepository weeks;
    @Autowired StaffModerationProfileRepository profiles;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired WebApplicationContext context;
    MockMvc mvc;
    Integer staffId;
    LocalDate monday=LocalDate.of(2026,12,14), next=LocalDate.of(2026,12,21);

    private void admin() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "schedule-admin","",List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }
    @BeforeEach void setup() {
        weeks.deleteAll(); profiles.deleteAll(); configs.deleteAll(); configs.saveAndFlush(new StaffScheduleConfig());
        var role=roles.getByCode("ROLE_STAFF");
        if (role==null) { role=new RoleEntity(); role.setCode("ROLE_STAFF"); role.setName("Staff"); role=roles.save(role); }
        var user=new UserEntity(); user.setUsername("schedule_"+UUID.randomUUID()); user.setPassword("unused");
        user.setRole(role); user.setFullname("Nhân viên kiểm duyệt"); user=users.save(user); staffId=user.getId();
        admin(); ReflectionTestUtils.setField(service,"clock",Clock.fixed(Instant.parse("2026-12-14T00:00:00Z"),ZoneOffset.UTC));
        service.profile(staffId,"review"+staffId+"@gmail.com",true,-1);
        mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    private void assign(LocalDate date) {
        var preview=service.preview(staffId,date,date,List.of(date.getDayOfWeek().getValue()),List.of(1,2),false);
        service.assign(preview);
    }
    @Test void accountGmailDefaultsApplyToDisplayAssignmentsAndDutyUntilProfileIsSaved() {
        profiles.deleteById(staffId);
        var staff = users.findById(staffId).orElseThrow();
        String email = "account" + staffId + "@gmail.com";
        staff.setEmail("  " + email.toUpperCase(Locale.ROOT) + "  ");
        users.saveAndFlush(staff);

        var person = service.person(staffId,next);
        assertEquals(email,person.email());
        assertTrue(person.enabled());
        assertEquals(-1,person.version());
        assertFalse(profiles.existsById(staffId));
        assertTrue(service.staff(next,email,true).stream().anyMatch(p -> p.id().equals(staffId)));
        assign(next);
        var recipients = service.onDuty(Instant.parse("2026-12-21T01:00:00Z")).recipients();
        assertEquals(email,recipients.getFirst().email());

        service.profile(staffId,"override"+staffId+"@gmail.com",false,person.version());
        assertFalse(service.person(staffId,next).enabled());
        assertEquals("override"+staffId+"@gmail.com",service.person(staffId,next).email());
        assertTrue(service.onDuty(Instant.parse("2026-12-21T01:00:00Z")).recipients().isEmpty());
    }
    @Test void missingOrNonGmailAccountEmailDefaultsToEmptyAndDisabled() {
        profiles.deleteById(staffId);
        var staff = users.findById(staffId).orElseThrow();
        for (String email : Arrays.asList(null,"  ","staff"+staffId+"@example.com","invalid"+staffId+"@gmail.com.extra")) {
            staff.setEmail(email);
            staff = users.saveAndFlush(staff);
            var person = service.person(staffId,next);
            assertEquals("",person.email());
            assertFalse(person.enabled());
            assertThrows(PropertyProblem.class,() -> service.preview(staffId,next,next,List.of(1),List.of(1),false));
        }
    }
    @Test void persistsBothShiftsAndFiltersDutyBoundaries() {
        assign(next);
        assertEquals(2,service.person(staffId,next).shifts());
        assertEquals(1,service.onDuty(Instant.parse("2026-12-21T01:00:00Z")).recipients().size());
        assertTrue(service.onDuty(Instant.parse("2026-12-21T05:00:00Z")).recipients().isEmpty());
        assertEquals(2,service.onDuty(Instant.parse("2026-12-21T06:00:00Z")).shift());
        assertTrue(service.onDuty(Instant.parse("2026-12-21T10:00:00Z")).recipients().isEmpty());
    }
    @Test void inheritanceBackfillsButPreviewDoesNotPersistAndEmptyStaysEmpty() {
        assign(next);
        long count=weeks.count();
        var preview=service.week(next.plusWeeks(3)); assertTrue(preview.preview()); assertEquals(count,weeks.count());
        assertEquals(1,preview.shifts().getFirst().cells().getFirst().people().size());
        assertEquals(1,service.onDuty(next.plusWeeks(3).atTime(9,0).atZone(StaffScheduleServiceImpl.ZONE).toInstant()).recipients().size());
        assertEquals(count+3,weeks.count());
        var emptyWeek=next.plusWeeks(4); service.copy(emptyWeek,-1,true);
        assertTrue(service.week(emptyWeek.plusWeeks(1)).shifts().getFirst().cells().getFirst().people().isEmpty());
    }
    @Test void repeatedRangeAndConcurrentConfirmDoNotCreateDuplicates() throws Exception {
        var preview=service.preview(staffId,next,next.plusWeeks(1),List.of(1),List.of(1,2),false);
        var pool=Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> save=() -> { admin(); try { service.assign(preview); return true; }
                catch(PropertyProblem ex) { assertEquals(409,ex.getStatus()); return false; }
                finally { SecurityContextHolder.clearContext(); } };
            var results=pool.invokeAll(List.of(save,save));
            assertEquals(1,results.stream().filter(f -> { try { return f.get(); } catch(Exception e) { throw new RuntimeException(e); }}).count());
        } finally { pool.shutdownNow(); }
        admin(); assertEquals(2,service.person(staffId,next).shifts()); assertEquals(2,service.person(staffId,next.plusWeeks(1)).shifts());
        var repeat=service.preview(staffId,next,next,List.of(1),List.of(1,2),false);
        assertTrue(service.assign(repeat).contains("thêm 0"));
    }
    @Test void disabledStaffNotCopiedOrRoutedAndStalePreviewRejected() {
        assign(next); var preview=service.preview(staffId,next.plusDays(1),next.plusDays(1),List.of(2),List.of(1),false);
        var p=service.person(staffId,next); service.profile(staffId,p.email(),false,p.version());
        assertThrows(PropertyProblem.class,() -> service.assign(preview));
        assertTrue(service.onDuty(Instant.parse("2026-12-21T02:00:00Z")).recipients().isEmpty());
        assertEquals("backup@example.com",service.onDuty(Instant.parse("2026-12-21T02:00:00Z")).fallbackEmail());
        assertTrue(service.week(next.plusWeeks(1)).shifts().getFirst().cells().getFirst().people().isEmpty());
    }
    @Test void changingDefaultsDoesNotRewriteSavedWeek() {
        assign(next); var cfg=service.configuration();
        service.configure(LocalTime.of(7,0),LocalTime.of(11,0),LocalTime.of(12,0),LocalTime.of(16,0),cfg.version());
        assertEquals(LocalTime.of(8,0),service.week(next).shifts().getFirst().start());
        assertEquals(LocalTime.of(7,0),service.week(next.plusWeeks(1)).shifts().getFirst().start());
        assertThrows(PropertyProblem.class,() -> service.configure(LocalTime.of(9,0),LocalTime.of(14,0),LocalTime.of(13,0),LocalTime.of(17,0),service.configuration().version()));
    }
    @Test void removeIsScopedToOneStaffAndPastShiftsCannotBeEdited() {
        assign(next);
        var other=new UserEntity(); other.setUsername("schedule_other_"+UUID.randomUUID()); other.setPassword("unused");
        other.setRole(roles.getByCode("ROLE_STAFF")); other=users.save(other);
        service.profile(other.getId(),"review"+other.getId()+"@gmail.com",true,-1);
        service.assign(service.preview(other.getId(),next,next,List.of(1),List.of(1,2),false));
        var preview=service.preview(staffId,next,next,List.of(1),List.of(1),true); service.assign(preview);
        assertEquals(1,service.person(staffId,next).shifts());
        assertEquals(2,service.person(other.getId(),next).shifts());
        assertThrows(PropertyProblem.class,() -> service.preview(staffId,monday.minusDays(1),monday,List.of(1),List.of(1),false));
    }
    @Test void copyReplacesExistingWeekWithoutUniqueKeyCollisions() {
        assign(next); assign(next.plusWeeks(1));
        var target=service.week(next.plusWeeks(1));
        service.copy(target.start(),target.version(),false);
        assertEquals(2,service.person(staffId,target.start()).shifts());
        service.copy(target.start(),service.week(target.start()).version(),true);
        assertEquals(0,service.person(staffId,target.start()).shifts());
        assertThrows(PropertyProblem.class,() -> service.copy(target.start(),target.version(),false));
    }
    @Test void adminTemplatesRenderAndSecurityProtectsWrites() throws Exception {
        assign(next);
        mvc.perform(get("/admin/staff").with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/admin/staff/"+staffId).param("week",next.toString()).with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/admin/staff-schedule").param("week",next.toString()).with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/admin/staff").param("week",next.plusDays(2).toString()).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(model().attribute("selectedWeek",next))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/admin/staff-schedule?week="+next)));
        mvc.perform(get("/admin/staff").param("week","invalid-date").with(user("admin").roles("ADMIN")))
                .andExpect(status().isUnprocessableEntity());
        var staff = users.findById(staffId).orElseThrow();
        mvc.perform(get("/admin/staff-schedule").param("week",next.toString())
                        .with(user(staff.getUsername()).roles("STAFF")))
                .andExpect(status().isOk()).andExpect(model().attribute("ownShifts",2L))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Chỉ hiện ca của tôi")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("/admin/staff-schedule/configure"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("/admin/staff-schedule/copy"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(staff.getEmail() == null ? "review"+staffId+"@gmail.com" : staff.getEmail()))));
        mvc.perform(get("/admin/staff").with(user("staff").roles("STAFF"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/staff/"+staffId).with(user("staff").roles("STAFF"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/staff-schedule").with(user("customer").roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/staff-schedule/copy").with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/error").with(csrf()).with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden()).andExpect(view().name("error/error"));
        mvc.perform(post("/admin/staff-schedule/copy").with(csrf()).with(user("staff").roles("STAFF"))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/staff-schedule/configure").with(csrf()).with(user("staff").roles("STAFF"))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/staff/"+staffId+"/assignments/preview").with(csrf()).with(user("admin").roles("ADMIN"))
                .param("from",next.toString()).param("to",next.toString()).param("days","1").param("shifts","1")
                .param("week",next.plusWeeks(1).toString()))
                .andExpect(status().isOk()).andExpect(model().attribute("selectedWeek",next.plusWeeks(1)))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Xác nhận lưu")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/admin/staff/"+staffId+"?week="+next.plusWeeks(1))));
        var person=service.person(staffId,next);
        mvc.perform(post("/admin/staff/"+staffId+"/moderation-profile").with(csrf()).with(user("admin").roles("ADMIN"))
                .param("email",person.email()).param("enabled","true").param("version",Long.toString(person.version()))
                .param("week",next.plusDays(2).toString()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/admin/staff/"+staffId+"?week="+next));
        var configuration=service.configuration();
        mvc.perform(post("/admin/staff-schedule/configure").with(csrf()).with(user("admin").roles("ADMIN"))
                .param("firstStart","08:00").param("firstEnd","12:00").param("secondStart","13:00").param("secondEnd","17:00")
                .param("version",Long.toString(configuration.version())).param("week",next.plusDays(2).toString()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/admin/staff-schedule?week="+next));
        admin();
        var preview=service.preview(staffId,next,next,List.of(1),List.of(1),false);
        mvc.perform(post("/admin/staff/"+staffId+"/assignments").with(csrf()).with(user("admin").roles("ADMIN"))
                .param("from",next.toString()).param("to",next.toString()).param("days","1").param("shifts","1")
                .param("versions",preview.versions()).param("week",next.plusWeeks(1).toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/staff/"+staffId+"?week="+next.plusWeeks(1)));
    }
}
