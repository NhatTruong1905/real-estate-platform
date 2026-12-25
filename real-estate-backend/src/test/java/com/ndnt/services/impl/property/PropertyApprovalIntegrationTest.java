package com.ndnt.services.impl.property;

import com.ndnt.controlleradvices.exceptions.PropertyProblem;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ndnt.model.dto.*;
import com.ndnt.model.entity.*;
import com.ndnt.model.enums.StatusProperty;
import com.ndnt.repositories.*;
import com.ndnt.services.interfaces.auth.*;
import com.ndnt.services.interfaces.property.*;
import com.ndnt.services.interfaces.customer.*;
import com.ndnt.services.interfaces.chat.*;
import com.ndnt.services.interfaces.user.*;
import com.ndnt.services.interfaces.catalog.*;
import com.ndnt.services.interfaces.dashboard.*;
import com.ndnt.services.interfaces.mail.*;
import com.ndnt.services.interfaces.storage.*;
import com.ndnt.services.interfaces.property.*;
import com.ndnt.utils.JwtUtils;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.config.location=classpath:test.properties","spring.datasource.url=jdbc:h2:mem:approval;MODE=MYSQL;NON_KEYWORDS=USER;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
    "spring.jpa.show-sql=false", "property.mail.worker-enabled=false", "property.mail.max-attempts=2", "property.index.service-token=test-ai-token"})
@TestPropertySource("/test.properties")
class PropertyApprovalIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired PropertyService service;
    @Autowired PropertyRepository properties;
    @jakarta.persistence.PersistenceContext jakarta.persistence.EntityManager entityManager;
    @Autowired PropertyMailEventRepository events;
    @Autowired PropertyIndexEventRepository indexEvents;
    @Autowired PropertyMailDelivery delivery;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired WardRepository wards;
    @Autowired DistrictRepository districts;
    @Autowired PropertyTypeRepository types;
    @Autowired PropertyCategoryRepository categories;
    @Autowired AssignmentPropertyRepository assignments;
    @Autowired AssignmentInteractionRepository interactionAssignments;
    @Autowired InteractionRepository interactions;
    @Autowired InteractionTypeRepository interactionTypes;
    @Autowired PropertyImageRepository propertyImages;
    @Autowired ImageStorageService imageStorage;
    @Autowired SellerCustomerService sellerCustomers;
    @Autowired ViewingAppointmentService appointmentService;
    @Autowired ViewingAppointmentRepository appointments;
    @Autowired LiveChatService liveChat;
    @Autowired FavoritePropertyService favorites;
    @Autowired JwtUtils jwt;
    @Autowired org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder passwordEncoder;
    @MockitoBean AddressParseService parser;

    @MockitoBean PropertyMailer mailer;
    @MockitoBean com.ndnt.services.interfaces.storage.ObjectStorage objectStorage;
    MockMvc mvc;
    ObjectMapper json = new ObjectMapper();
    UserEntity owner, other, staff, unassigned, admin;
    Integer wardId, typeId, categoryId;
    TransactionTemplate tx;

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        tx = new TransactionTemplate(transactionManager);
        String suffix = UUID.randomUUID().toString().substring(0,8);
        RoleEntity userRole = role("USER", suffix), staffRole = role("STAFF",suffix), adminRole = role("ADMIN",suffix);
        owner = account("owner"+suffix, userRole); other = account("other"+suffix,userRole);
        staff = account("staff"+suffix,staffRole); unassigned = account("unassigned"+suffix,staffRole); admin = account("admin"+suffix,adminRole);
        DistrictEntity d = new DistrictEntity(); d.setCode("D"+suffix); d.setName("Quận thử"); d = districts.save(d);
        WardEntity w = new WardEntity(); w.setCode("W"+suffix); w.setName("Phường thử "+suffix); w.setDistrict(d); wardId = wards.save(w).getId();
        PropertyTypeEntity t = new PropertyTypeEntity(); t.setCode("T"+suffix); t.setName("Nhà thử"); typeId = types.save(t).getId();
        PropertyCategoryEntity c = new PropertyCategoryEntity(); c.setCode("C"+suffix); c.setName("Bán thử"); categoryId = categories.save(c).getId();
        reset(parser,mailer);
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test void locationCatalogFiltersWardsAndHandlesInvalidDistricts() throws Exception {
        Integer districtId = tx.execute(s -> wards.findById(wardId).orElseThrow().getDistrict().getId());
        String token = bearer(owner);
        mvc.perform(get("/api/secure/locations/districts"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/secure/locations/districts").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[*].id", org.hamcrest.Matchers.hasItem(districtId)));
        mvc.perform(get("/api/secure/locations/districts/" + districtId + "/wards").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(wardId));
        DistrictEntity empty = new DistrictEntity();
        empty.setName("Quận chưa có phường"); empty.setCode(UUID.randomUUID().toString());
        Integer emptyId = districts.save(empty).getId();
        mvc.perform(get("/api/secure/locations/districts/" + emptyId + "/wards").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        for (String invalid : List.of("0", "-1", "abc")) {
            mvc.perform(get("/api/secure/locations/districts/" + invalid + "/wards").header("Authorization", token))
                    .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("INVALID_DISTRICT"));
        }
        mvc.perform(get("/api/secure/locations/districts/2147483647/wards").header("Authorization", token))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("DISTRICT_NOT_FOUND"));
        mvc.perform(get("/api/secure/property-options").param("includeWards", "false").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.wards").isEmpty());
        mvc.perform(get("/api/secure/property-options").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.wards[*].id", org.hamcrest.Matchers.hasItem(wardId)));
    }

    @Test void propertyValidatesDistrictWardPairAndReturnsDistrictForEditing() {
        auth(owner);
        Integer districtId = tx.execute(s -> wards.findById(wardId).orElseThrow().getDistrict().getId());
        PropertyDTO request = form(); request.setDistrictId(districtId);
        PropertyDTO saved = service.saveOwnedProperty(request);
        assertEquals(districtId, saved.getDistrictId());
        assertEquals(districtId, service.findOwnedById(saved.getId()).getDistrictId());
        PropertyDTO mismatch = form(); mismatch.setDistrictId(Integer.MAX_VALUE);
        assertEquals("wardId", assertThrows(PropertyProblem.class, () -> service.saveOwnedProperty(mismatch)).getFields().keySet().iterator().next());
        PropertyDTO missing = form(); missing.setDistrictId(districtId); missing.setWardId(null);
        assertThrows(PropertyProblem.class, () -> service.saveOwnedProperty(missing));
        verifyNoInteractions(parser);
    }
    RoleEntity role(String code, String suffix) {

        return roles.findAll().stream().filter(r -> r.getCode().equals("ROLE_"+code)).findFirst().orElseGet(() -> {
            RoleEntity r = new RoleEntity(); r.setCode("ROLE_"+code); r.setName(code); return roles.save(r);
        });
    }
    UserEntity account(String name,RoleEntity role) {
        UserEntity u = new UserEntity(); u.setUsername(name); u.setPassword("test-only"); u.setRole(role);
        u.setEmail(name+"@example.invalid"); u.setFullname("Chủ <b>thử</b>"); return users.save(u);
    }
    void auth(UserEntity actor) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(actor.getUsername(),null,
            List.of(new SimpleGrantedAuthority(actor.getRole().getCode()))));
    }
    String bearer(UserEntity actor) throws Exception {
        UserDTO dto = new UserDTO(); dto.setId(actor.getId()); dto.setUsername(actor.getUsername()); dto.setRoleCode(actor.getRole().getCode());
        return "Bearer "+jwt.generateToken(dto);
    }
    PropertyDTO form() {
        PropertyDTO dto = new PropertyDTO(); dto.setTitle("Nhà <script>thử</script>"); dto.setAddress("123 đường thử");
        dto.setLegal("Sổ hồng"); dto.setPrice(new BigDecimal("1000000")); dto.setArea(new BigDecimal("60"));
        dto.setTypeId(typeId); dto.setCategoryId(categoryId); dto.setWardId(wardId); dto.setCity("Hồ Chí Minh"); return dto;
    }
    PropertyDTO create() { auth(owner); return service.saveOwnedProperty(form()); }

    @Test void staffEntryAndMenuExposeOnlyAssignedManagementPages() throws Exception {
        PropertyDTO property = create();
        assign(property.getId());
        mvc.perform(get("/admin/").with(user(staff.getUsername()).roles("STAFF")))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/admin/properties-list"));
        mvc.perform(get("/admin").with(user(staff.getUsername()).roles("STAFF")))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/admin/properties-list"));
        String html = mvc.perform(get("/admin/properties-list").param("staffId",unassigned.getId().toString())
                        .with(user(staff.getUsername()).roles("STAFF")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(html.contains("href=\"/admin/properties-edit-"+property.getId()+"\""));
        assertTrue(html.contains("href=\"/admin/interactions-list\""));
        assertTrue(html.contains("href=\"/admin/staff-schedule\""));
        for (String path : List.of("/admin/users-list", "/admin/staff",
                "/admin/property-types-list", "/admin/interaction-types-list", "/admin/roles-list",
                "/admin/districts-list", "/admin/wards-list", "/admin/properties-edit", "/admin/interactions-edit")) {
            assertFalse(html.contains("href=\""+path+"\""),path);
            mvc.perform(get(path).with(user(staff.getUsername()).roles("STAFF")))
                    .andExpect(status().isForbidden());
        }
        assertFalse(html.contains("id=\"assignModal\""));
        for (String path : List.of("/admin/api/user-stats", "/admin/api/property-stats", "/admin/api/interaction-stats")) {
            mvc.perform(get(path).with(user(staff.getUsername()).roles("STAFF"))).andExpect(status().isForbidden());
        }
        mvc.perform(post("/admin/api/users").with(csrf()).with(user(staff.getUsername()).roles("STAFF")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/api/assignment").with(csrf()).with(user(staff.getUsername()).roles("STAFF")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/api/assignment-interaction").with(csrf()).with(user(staff.getUsername()).roles("STAFF")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/").with(user(owner.getUsername()).roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/").with(anonymous())).andExpect(status().is3xxRedirection());
        mvc.perform(get("/admin/").with(user(admin.getUsername()).roles("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/admin/users-list").with(user(admin.getUsername()).roles("ADMIN"))).andExpect(status().isOk());
    }

    @Test void staffCanSignInToAdminAndReachAssignedPropertyList() throws Exception {
        staff.setPassword(passwordEncoder.encode("staff-entry-test"));
        users.saveAndFlush(staff);
        SecurityContextHolder.clearContext();
        var login = mvc.perform(post("/admin/login").with(csrf())
                        .param("username",staff.getUsername()).param("password","staff-entry-test"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/admin/"))
                .andReturn();
        var session = (org.springframework.mock.web.MockHttpSession) login.getRequest().getSession(false);
        assertNotNull(session);
        mvc.perform(get("/admin/").session(session)).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/properties-list"));
        mvc.perform(get("/admin/properties-list").session(session)).andExpect(status().isOk());
    }

    @Test void staffCannotCreateOrAccessAnotherStaffsProperty() throws Exception {
        PropertyDTO property = create();
        assign(property.getId());
        mvc.perform(get("/admin/properties-edit-"+property.getId()).with(user(staff.getUsername()).roles("STAFF")))
                .andExpect(status().isOk());
        mvc.perform(get("/admin/properties-edit-"+property.getId()).with(user(unassigned.getUsername()).roles("STAFF")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/admin/api/properties/"+property.getId()).with(csrf())
                        .with(user(unassigned.getUsername()).roles("STAFF"))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/api/properties").with(csrf()).with(user(staff.getUsername()).roles("STAFF"))
                        .contentType("application/json").content(json.writeValueAsString(form())))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/admin/api/properties/"+property.getId()).with(csrf())
                        .with(user(staff.getUsername()).roles("STAFF"))).andExpect(status().isNoContent());
        assertEquals(StatusProperty.DELETED.getStatus(),properties.findById(property.getId()).orElseThrow().getStatus());
    }

    @Test void staffInteractionReadsAndWritesRequireAssignment() throws Exception {
        PropertyDTO property = create();
        InteractionTypeEntity type = new InteractionTypeEntity();
        type.setCode("STAFF_TEST_"+staff.getId()); type.setName("Liên hệ thử");
        type = interactionTypes.save(type);
        InteractionEntity row = new InteractionEntity();
        row.setProperty(properties.getReferenceById(property.getId()));
        row.setSender(other); row.setReceiver(owner); row.setInteractionType(type); row.setMessage("Before");
        row = interactions.save(row);
        AssignmentInteractionEntity assignment = new AssignmentInteractionEntity();
        assignment.setStaff(staff); assignment.setInteraction(row); interactionAssignments.save(assignment);
        Integer id = row.getId();
        mvc.perform(get("/admin/interactions-list").with(user(staff.getUsername()).roles("STAFF"))
                        .param("staffId",unassigned.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/admin/interactions-edit-"+id)));
        mvc.perform(get("/admin/interactions-list").with(user(unassigned.getUsername()).roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("/admin/interactions-edit-"+id))));
        mvc.perform(get("/admin/interactions-edit-"+id).with(user(staff.getUsername()).roles("STAFF")))
                .andExpect(status().isOk());
        mvc.perform(get("/admin/interactions-edit-"+id).with(user(unassigned.getUsername()).roles("STAFF")))
                .andExpect(status().isForbidden());
        String payload = json.writeValueAsString(Map.of("id",id,"message","After","interactionTypeId",type.getId()));
        mvc.perform(post("/admin/api/interactions").with(csrf()).with(user(unassigned.getUsername()).roles("STAFF"))
                        .contentType("application/json").content(payload)).andExpect(status().isForbidden());
        mvc.perform(delete("/admin/api/interactions/"+id).with(csrf()).with(user(unassigned.getUsername()).roles("STAFF")))
                .andExpect(status().isForbidden());
        assertEquals("Before",interactions.findById(id).orElseThrow().getMessage());
        mvc.perform(post("/admin/api/interactions").with(csrf()).with(user(staff.getUsername()).roles("STAFF"))
                        .contentType("application/json").content("{\"message\":\"Unauthorized create\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/api/interactions").with(user(staff.getUsername()).roles("STAFF"))
                        .contentType("application/json").content(payload)).andExpect(status().isForbidden());
        mvc.perform(post("/admin/api/interactions").with(csrf()).with(user(staff.getUsername()).roles("STAFF"))
                        .contentType("application/json").content(payload)).andExpect(status().isOk());
        assertEquals("After",interactions.findById(id).orElseThrow().getMessage());
        mvc.perform(delete("/admin/api/interactions/"+id).with(csrf()).with(user(staff.getUsername()).roles("STAFF")))
                .andExpect(status().isNoContent());
        assertEquals(0,interactions.findById(id).orElseThrow().getStatus());
    }

    @Test void ownerPaginationIsBoundedOrderedAndPrivate() throws Exception {
        PropertyDTO first = create(), second = create(), third = create();
        tx.executeWithoutResult(status -> {
            entityManager.createNativeQuery("update property set createddate = ?1, modifieddate = ?2 where id = ?3")
                    .setParameter(1, java.sql.Timestamp.from(Instant.parse("2025-12-31T00:00:00Z")))
                    .setParameter(2, java.sql.Timestamp.from(Instant.parse("2026-01-02T00:00:00Z")))
                    .setParameter(3, first.getId()).executeUpdate();
            entityManager.createNativeQuery("update property set createddate = ?1, modifieddate = null where id in (?2, ?3)")
                    .setParameter(1, java.sql.Timestamp.from(Instant.parse("2026-01-01T00:00:00Z")))
                    .setParameter(2, second.getId()).setParameter(3, third.getId()).executeUpdate();
        });
        auth(other); PropertyDTO otherProperty = service.saveOwnedProperty(form());
        clearInvocations(objectStorage);

        mvc.perform(get("/api/secure/properties").header("Authorization", bearer(owner))
                .param("page", "2").param("limit", "2"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.content.length()").value(1))
            .andExpect(jsonPath("$.data.content[0].id").value(second.getId()))
            .andExpect(jsonPath("$.data.totalItems").value(3))
            .andExpect(jsonPath("$.data.currentPage").value(2))
            .andExpect(jsonPath("$.data.totalPages").value(2));
        verify(objectStorage, never()).listPropertyImages(second.getId());
        verify(objectStorage, never()).listPropertyImages(first.getId());
        verify(objectStorage, never()).listPropertyImages(third.getId());
        verify(objectStorage, never()).listPropertyImages(otherProperty.getId());

        mvc.perform(get("/api/secure/properties").header("Authorization", bearer(owner))
                .param("page", "1").param("limit", "2"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.content.length()").value(2))
            .andExpect(jsonPath("$.data.content[0].id").value(first.getId()))
            .andExpect(jsonPath("$.data.content[1].id").value(third.getId()));
        mvc.perform(get("/api/secure/properties").header("Authorization", bearer(owner)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[0].id").value(first.getId()))
            .andExpect(jsonPath("$.data[1].id").value(third.getId()))
            .andExpect(jsonPath("$.data[2].id").value(second.getId()));
        mvc.perform(get("/api/secure/properties").header("Authorization", bearer(other))
                .param("page", "1").param("limit", "2"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalItems").value(1))
            .andExpect(jsonPath("$.data.content[0].id").value(otherProperty.getId()));

        clearInvocations(objectStorage);
        mvc.perform(get("/api/secure/properties").header("Authorization", bearer(owner))
                .param("page", "5").param("limit", "2"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.content").isEmpty())
            .andExpect(jsonPath("$.data.totalItems").value(3));
        verifyNoInteractions(objectStorage);
        mvc.perform(get("/api/secure/properties").param("page", "1").param("limit", "2"))
            .andExpect(status().isUnauthorized());

        auth(admin);
        service.createOrUpdateProperty(decision(third, StatusProperty.PUBLISHED.getStatus(), null));
        service.createOrUpdateProperty(decision(first, StatusProperty.PUBLISHED.getStatus(), null));
        mvc.perform(get("/api/properties").param("page", "1").param("limit", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.content[0].id").value(third.getId()))
            .andExpect(jsonPath("$.data.content[1].id").value(first.getId()));
    }

    @Test void indexingOutboxVersionsAndProtectedSourceFollowApprovalAndDeletion() throws Exception {
        PropertyDTO property = create();
        assign(property.getId());
        assertEquals(1L,properties.findById(property.getId()).orElseThrow().getIndexVersion());
        mvc.perform(get("/api/internal/ai/properties/"+property.getId())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/internal/ai/properties/"+property.getId()).header("X-AI-Service-Token","test-ai-token"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.public").value(false)).andExpect(jsonPath("$.text").value(""));
        auth(staff);
        service.createOrUpdateProperty(decision(property,StatusProperty.PUBLISHED.getStatus(),null));
        mvc.perform(get("/api/internal/ai/properties/"+property.getId()).header("X-AI-Service-Token","test-ai-token"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.public").value(true)).andExpect(jsonPath("$.version").value(2))
            .andExpect(jsonPath("$.metadata.property_id").value(property.getId())).andExpect(jsonPath("$.metadata.email").doesNotExist());
        var approval = indexEvents.findAll().stream().filter(e -> e.getPropertyId().equals(property.getId()) && e.getAggregateVersion()==2).findFirst().orElseThrow();
        assertEquals("property.approved",approval.getRoutingKey());
        auth(staff);
        service.deleteProperty(property.getId());
        mvc.perform(get("/api/internal/ai/properties/resolve").param("ids",property.getId().toString()).header("X-AI-Service-Token","test-ai-token"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.records[0].public").value(false)).andExpect(jsonPath("$.records[0].version").value(3));
        assertEquals(3,indexEvents.findAll().stream().filter(e -> e.getPropertyId().equals(property.getId())).count());
    }

    @Test void indexingOutboxRollsBackWithBusinessTransaction() {
        long count = indexEvents.count();
        tx.executeWithoutResult(status -> { create(); status.setRollbackOnly(); });
        assertEquals(count,indexEvents.count());
    }
    void assign(Integer id) {
        tx.executeWithoutResult(s -> { AssignmentPropertyEntity a = new AssignmentPropertyEntity();
            a.setStaff(users.findById(staff.getId()).orElseThrow()); a.setProperty(properties.findById(id).orElseThrow()); assignments.save(a); });
    }
    PropertyDTO decision(PropertyDTO property, String status, String reason) {
        property.setStatus(status); property.setRejectionReason(reason); return property;
    }
    MockMultipartHttpServletRequestBuilder createRequest() {
        return multipart("/api/secure/properties").param("title","Nhà thử").param("address","123 đường thử")
            .param("legal","Sổ hồng").param("price","1000000").param("area","60")
            .param("typeId",typeId.toString()).param("categoryId",categoryId.toString()).param("wardId",wardId.toString());
    }
    PropertyMailEvent event(Integer id,String type) {
        return events.findAll().stream().filter(e -> e.getPropertyId().equals(id) && e.getEventType().equals(type)).findFirst().orElseThrow();
    }

    @Test void rejectedListingCanBeRevisedAndReviewedAgain() throws Exception {
        PropertyDTO property = create();
        int id = property.getId();
        auth(admin);
        service.createOrUpdateProperty(decision(property, StatusProperty.REJECTED.getStatus(), "Bổ sung pháp lý"));

        String detailUrl = "/api/secure/properties/" + id + "/mine";
        mvc.perform(get(detailUrl).header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.status").value(StatusProperty.REJECTED.getStatus()))
                .andExpect(jsonPath("$.data.rejectionReason").value("Bổ sung pháp lý"));
        mvc.perform(get(detailUrl).header("Authorization", bearer(other))).andExpect(status().isNotFound());

        mvc.perform(createRequest().param("id", String.valueOf(id)).param("rejectedDraft", "true").param("images", "")
                        .param("city", "Cần Thơ")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.city").value("Cần Thơ"))
                .andExpect(jsonPath("$.data.status").value(StatusProperty.REJECTED.getStatus()))
                .andExpect(jsonPath("$.data.rejectionReason").value("Bổ sung pháp lý"));
        assertEquals(2, events.countByPropertyId(id));

        String url = "/api/secure/properties/" + id + "/resubmit";
        mvc.perform(post(url).header("Authorization", bearer(other))).andExpect(status().isForbidden());
        mvc.perform(post(url).header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(StatusProperty.PENDING.getStatus()))
                .andExpect(jsonPath("$.data.rejectionReason").doesNotExist());
        mvc.perform(post(url).header("Authorization", bearer(owner))).andExpect(status().isConflict());
        var notifications = events.findAll().stream()
                .filter(mail -> mail.getPropertyId().equals(id) && mail.getEventType().equals("RESUBMITTED")).toList();
        assertEquals(1, notifications.size());
        assertEquals("moderation@nhtr.id.vn", notifications.getFirst().getRecipient());

        auth(admin);
        assertEquals(409, assertThrows(PropertyProblem.class, () ->
                service.createOrUpdateProperty(decision(property, StatusProperty.PUBLISHED.getStatus(), null))).getStatus());
        service.createOrUpdateProperty(decision(service.findById(id), StatusProperty.REJECTED.getStatus(), "Sửa ảnh"));
        var rejections = events.findAll().stream()
                .filter(mail -> mail.getPropertyId().equals(id) && mail.getEventType().equals("REJECTED")).toList();
        assertEquals(2, rejections.size());
        assertNotEquals(rejections.get(0).getEventKey(), rejections.get(1).getEventKey());
    }

    @Test void createReturnsPersistedDtoIgnoresClientAuthorityAndQueuesTrustedMail() throws Exception {
        var result = mvc.perform(createRequest().header("Authorization",bearer(owner))
            .param("userId",other.getId().toString()).param("userEmail","attacker@example.invalid")
            .param("status",StatusProperty.PUBLISHED.getStatus()).param("reviewedBy",staff.getId().toString()).param("rejectionReason","forged"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").isNumber())
            .andExpect(jsonPath("$.data.createdDate").exists()).andExpect(jsonPath("$.data.status").value(StatusProperty.PENDING.getStatus()))
            .andExpect(jsonPath("$.data.rejectionReason").doesNotExist()).andReturn();
        int id = json.readTree(result.getResponse().getContentAsString()).path("data").path("id").asInt();
        assertEquals(owner.getId(), tx.execute(s -> properties.findById(id).orElseThrow().getUser().getId()));
        var event = event(id,"RECEIVED"); assertEquals(owner.getEmail(),event.getRecipient());
        assertEquals("Tin đăng đã được tiếp nhận | Nhà Thật",event.getSubject());
        assertTrue(event.getTextBody().contains("Tin đang chờ xét duyệt")); assertEquals(1,events.countByPropertyId(id));
        verifyNoInteractions(parser, mailer);
        mvc.perform(get("/api/properties").param("title","Nhà thử")).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.content[?(@.id == "+id+")]").isEmpty());
    }

    @Test void invalidCreateFkAndParserFailureReturn422WithoutWritingOrSending() throws Exception {
        long count = properties.count(), mailCount = events.count();
        mvc.perform(createRequest().with(request -> { request.setParameter("typeId","999999"); return request; }).header("Authorization",bearer(owner)))
            .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.detail").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.data.typeId").exists());
        var missingWard = createRequest().with(request -> { request.removeParameter("wardId"); return request; });
        when(parser.parseAddress(anyString())).thenThrow(new RuntimeException("provider unavailable"));
        mvc.perform(missingWard.header("Authorization",bearer(owner))).andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.data.wardId").exists());
        mvc.perform(createRequest().with(request -> { request.setParameter("title", " "); return request; })
            .header("Authorization",bearer(owner))).andExpect(status().isBadRequest());
        assertEquals(count,properties.count()); assertEquals(mailCount,events.count()); verifyNoInteractions(mailer);
    }

    @Test void parserCanResolveWardOnlyWhenNoExplicitSelection() throws Exception {
        when(parser.parseAddress(anyString())).thenReturn(new AddressParseResult("123 đường thử", wards.findById(wardId).orElseThrow().getName(), "Quận thử", "Hồ Chí Minh"));
        PropertyDTO request=form(); request.setWardId(null); auth(owner);
        PropertyDTO saved = service.saveOwnedProperty(request); assertNotNull(saved.getWardId());
        verify(parser).parseAddress(anyString());
    }

    @Test void optionsRequireJwtAndReturnOnlyOptionFields() throws Exception {
        mvc.perform(get("/api/secure/property-options")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/secure/property-options").header("Authorization",bearer(owner)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.types[0].id").isNumber())
            .andExpect(jsonPath("$.data.types[0].name").exists()).andExpect(jsonPath("$.data.types[0].code").doesNotExist())
            .andExpect(jsonPath("$.data.wards[0].districtName").exists()).andExpect(jsonPath("$.data.wards[0].createdBy").doesNotExist());
    }

    @Test void unicodeWhitespaceOnlyReasonIsRejectedWithoutMutationOrEvent() throws Exception {
        PropertyDTO property=create(); assign(property.getId());
        Date modified=properties.findById(property.getId()).orElseThrow().getModifiedDate();
        for (String blank : List.of("\u00A0", "\u202F", "\uFEFF", " \t\n\u00A0\u202F\u2003\uFEFF ")) {
            decision(property,StatusProperty.REJECTED.getStatus(),blank);
            mvc.perform(post("/admin/api/properties").with(user(staff.getUsername()).roles("STAFF")).with(csrf())
                .contentType("application/json").content(json.writeValueAsString(property)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.data.rejectionReason").exists());
            PropertyEntity stored=properties.findById(property.getId()).orElseThrow();
            assertEquals(StatusProperty.PENDING.getStatus(),stored.getStatus());
            assertNull(stored.getRejectionReason()); assertNull(stored.getReviewedBy()); assertNull(stored.getReviewedAt());
            assertEquals(modified,stored.getModifiedDate()); assertEquals(1,events.countByPropertyId(property.getId()));
        }
        verifyNoInteractions(mailer);
    }

    @Test void paddedUnicodeReasonIsNormalizedBeforeLengthCheckAndMailSnapshot() throws Exception {
        PropertyDTO property=create(); assign(property.getId());

        String normalized="Thiếu\u00A0giấy\u202Ftờ <b> & xác nhận";
        String padding="\u00A0\u202F\uFEFF \t\u2003";
        decision(property,StatusProperty.REJECTED.getStatus(),padding.repeat(200)+normalized+padding.repeat(200));
        mvc.perform(post("/admin/api/properties").with(user(staff.getUsername()).roles("STAFF")).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(property)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.rejectionReason").value(normalized));
        PropertyEntity stored=properties.findById(property.getId()).orElseThrow();
        assertEquals(normalized,stored.getRejectionReason()); assertEquals(staff.getId(),stored.getReviewedBy());
        assertNotNull(stored.getReviewedAt()); assertEquals(StatusProperty.REJECTED.getStatus(),stored.getStatus());
        PropertyMailEvent mail=event(property.getId(),"REJECTED");
        assertTrue(mail.getTextBody().contains("Lý do từ chối\n"+stored.getRejectionReason()));
        assertTrue(mail.getHtmlBody().contains(org.springframework.web.util.HtmlUtils.htmlEscape(normalized,"UTF-8")));
        assertFalse(mail.getTextBody().contains("\uFEFF")); assertEquals(2,events.countByPropertyId(property.getId()));
        verifyNoInteractions(mailer);
    }

    @Test void rejectRequiresReasonAndAssignmentAndPreservesOwnerAuditOnEdit() throws Exception {
        PropertyDTO property = create(); assign(property.getId());
        decision(property,StatusProperty.REJECTED.getStatus(),"   ");
        mvc.perform(post("/admin/api/properties").with(user(staff.getUsername()).roles("STAFF")).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(property)))
            .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.data.rejectionReason").exists());
        assertEquals(1,events.countByPropertyId(property.getId()));
        property.setRejectionReason(null);
        mvc.perform(post("/admin/api/properties").with(user(staff.getUsername()).roles("STAFF")).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(property)))
            .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.data.rejectionReason").exists());
        property.setRejectionReason("  Thiếu giấy tờ <script> & xác nhận  ");
        mvc.perform(post("/admin/api/properties").with(user(unassigned.getUsername()).roles("STAFF")).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(property))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/api/properties").with(user(staff.getUsername()).roles("STAFF"))
            .contentType("application/json").content(json.writeValueAsString(property))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/api/properties").with(user(owner.getUsername()).roles("USER")).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(property))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/api/properties").with(user(staff.getUsername()).roles("STAFF")).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(property))).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.rejectionReason").value("Thiếu giấy tờ <script> & xác nhận"))
            .andExpect(jsonPath("$.data.reviewedBy").value(staff.getId()));
        var event=event(property.getId(),"REJECTED");
        assertEquals("Tin đăng cần chỉnh sửa | Nhà Thật",event.getSubject());
        assertTrue(event.getTextBody().contains("Thiếu giấy tờ <script> & xác nhận"));
        assertTrue(event.getHtmlBody().contains("&lt;script&gt; &amp; xác nhận"));
        assertFalse(event.getHtmlBody().contains("<script>")); assertTrue(event.getHtmlBody().contains("&lt;b&gt;"));
        Date reviewedAt=tx.execute(s -> properties.findById(property.getId()).orElseThrow().getReviewedAt());
        auth(owner); PropertyDTO edit=service.findById(property.getId()); edit.setTitle("Đã điều chỉnh");
        edit.setStatus(StatusProperty.PENDING.getStatus()); edit.setRejectionReason("forged"); edit.setReviewedBy(other.getId()); edit.setUserId(other.getId());
        PropertyDTO saved=service.saveOwnedProperty(edit);
        assertEquals(StatusProperty.REJECTED.getStatus(),saved.getStatus()); assertEquals(staff.getId(),saved.getReviewedBy());
        assertEquals(reviewedAt,saved.getReviewedAt()); assertEquals(owner.getId(),saved.getUserId());
        assertEquals("Thiếu giấy tờ <script> & xác nhận",saved.getRejectionReason()); assertEquals(2,events.countByPropertyId(property.getId()));
    }

    @Test void approveRepeatedDecisionKeepsAuditAndSameStatusContentEditWorks() throws Exception {
        PropertyDTO property=create(); assign(property.getId()); auth(staff);
        assertEquals(1,service.findById(property.getId()).getAssignmentIds().size());
        service.createOrUpdateProperty(decision(property,StatusProperty.PUBLISHED.getStatus(),null));
        Date reviewedAt=property.getReviewedAt(); Date modified=property.getModifiedDate();
        service.createOrUpdateProperty(property);
        assertEquals(reviewedAt,property.getReviewedAt()); assertEquals(modified,property.getModifiedDate());
        property.setTitle("Staff sửa nội dung"); service.createOrUpdateProperty(property);
        assertEquals("Staff sửa nội dung",property.getTitle()); assertEquals(reviewedAt,property.getReviewedAt());
        assertEquals(2,events.countByPropertyId(property.getId()));
        var event=event(property.getId(),"APPROVED"); assertEquals("Tin đăng đã được phê duyệt | Nhà Thật",event.getSubject());
        assertTrue(event.getTextBody().contains("hiển thị công khai"));
        auth(other);
        assertNull(service.findById(property.getId()).getReviewedBy());
        mvc.perform(get("/api/properties").param("title","Staff sửa nội dung"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.content[0].reviewedBy").doesNotExist());
        property.setStatus(StatusProperty.REJECTED.getStatus()); property.setRejectionReason("Conflict"); auth(staff);
        assertEquals(409,assertThrows(PropertyProblem.class,()->service.createOrUpdateProperty(property)).getStatus());
    }

    @Test void missingPrivateDetailOwnershipAndFavoriteVisibility() throws Exception {
        PropertyDTO property=create();
        mvc.perform(get("/api/secure/properties/999999").header("Authorization",bearer(owner))).andExpect(status().isNotFound());
        mvc.perform(get("/api/secure/properties/"+property.getId()).header("Authorization",bearer(other))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/secure/properties/"+property.getId()).header("Authorization",bearer(other))).andExpect(status().isForbidden());
        auth(other); property.setTitle("Hijack");
        assertEquals(403,assertThrows(PropertyProblem.class,()->service.saveOwnedProperty(property)).getStatus());
        FavoritePropertyDTO favorite=new FavoritePropertyDTO(); favorite.setUserId(other.getId()); favorite.setPropertyIds(List.of(property.getId()));
        favorites.createOrUpdateFavoriteProperty(favorite);
        assertTrue(service.getFavoritePropertiesByUser(other.getId()).isEmpty());
        mvc.perform(post("/api/secure/favorite-properties").header("Authorization",bearer(other))
            .contentType("application/json").content(json.writeValueAsString(favorite))).andExpect(status().isNotFound());
        auth(admin); service.deleteProperty(property.getId());
        auth(other); assertEquals(404,assertThrows(PropertyProblem.class,()->service.findById(property.getId())).getStatus());
    }

    @Test void adminRetainsReviewPermissionAndRejectLengthBoundary() {
        PropertyDTO property=create(); auth(admin);
        property.setStatus(StatusProperty.REJECTED.getStatus()); property.setRejectionReason("x".repeat(1001));
        assertEquals(422,assertThrows(PropertyProblem.class,()->service.createOrUpdateProperty(property)).getStatus());
        property.setRejectionReason("x".repeat(1000)); service.createOrUpdateProperty(property);
        assertEquals(admin.getId(),property.getReviewedBy()); assertEquals(1000,property.getRejectionReason().length());
    }

    @Test void rollbackDoesNotPublishMailAndDeliveryRetriesSameEventWithoutRollingBackProperty() throws Exception {
        auth(owner); Integer id=tx.execute(status -> { PropertyDTO property=service.saveOwnedProperty(form()); status.setRollbackOnly(); return property.getId(); });
        assertFalse(properties.existsById(id)); assertEquals(0,events.countByPropertyId(id)); verifyNoInteractions(mailer);
        PropertyDTO property=create(); PropertyMailEvent event=event(property.getId(),"RECEIVED");
        doThrow(new IllegalStateException("secret provider payload")).when(mailer).send(any());
        delivery.deliver(event.getId()); var failed=events.findById(event.getId()).orElseThrow();
        assertEquals("PENDING",failed.getState()); assertEquals(1,failed.getAttempts()); assertTrue(failed.getNextAttemptAt().isAfter(Instant.now()));
        assertEquals("DELIVERY_FAILED",failed.getLastError()); assertEquals(StatusProperty.PENDING.getStatus(),properties.findById(property.getId()).orElseThrow().getStatus());
        delivery.deliver(event.getId()); verify(mailer,times(1)).send(any());
        tx.executeWithoutResult(s -> events.findById(event.getId()).orElseThrow().setNextAttemptAt(Instant.now().minusSeconds(1)));
        delivery.deliver(event.getId()); failed=events.findById(event.getId()).orElseThrow(); assertEquals("FAILED",failed.getState());
        assertEquals(2,failed.getAttempts()); assertEquals(1,events.countByPropertyId(property.getId()));
        PropertyDTO second=create(); var success=event(second.getId(),"RECEIVED"); reset(mailer);
        delivery.deliver(success.getId()); delivery.deliver(success.getId()); verify(mailer,times(1)).send(any());
        assertEquals("SENT",events.findById(success.getId()).orElseThrow().getState());
    }

    @Test void propertyGalleryPersistsMetadataAndRejectsAnotherPropertyImage() throws Exception {
        PropertyDTO property = create();
        auth(owner);
        when(objectStorage.provider()).thenReturn("r2");
        when(objectStorage.publicUrl(anyString())).thenAnswer(call -> "https://images.example.invalid/" + call.getArgument(0));
        when(objectStorage.managedKey(anyString())).thenAnswer(call -> {
            String url = call.getArgument(0);
            return Optional.of(url.substring("https://images.example.invalid/".length()));
        });
        var output = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(8, 8, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", output);
        PropertyDTO update = form();
        update.setId(property.getId());
        update.setFiles(List.of(new org.springframework.mock.web.MockMultipartFile("files", "house.png", "image/png", output.toByteArray())));
        PropertyDTO saved = service.saveOwnedProperty(update);
        assertEquals(1, saved.getImages().size());
        String url = saved.getImages().getFirst();
        assertTrue(url.startsWith("https://images.example.invalid/properties/" + property.getId() + "/"));
        verify(objectStorage).put(startsWith("properties/" + property.getId() + "/"), any());
        clearInvocations(objectStorage);
        assertEquals(List.of(url), service.findById(property.getId()).getImages());
        verifyNoInteractions(objectStorage);
        PropertyDTO invalid = form();
        invalid.setId(property.getId());
        invalid.setImages(List.of("https://images.example.invalid/properties/999/foreign.jpg"));
        assertEquals(422, assertThrows(PropertyProblem.class, () -> service.saveOwnedProperty(invalid)).getStatus());
        auth(other);
        assertEquals(404, assertThrows(PropertyProblem.class, () -> service.findById(property.getId())).getStatus());
    }

    @Test void galleryOrderRemovalAndRollbackAreTransactional() {
        PropertyDTO property = create();
        when(objectStorage.provider()).thenReturn("r2");
        String base = "https://images.example.invalid/properties/" + property.getId() + "/";
        String first = base + "1761318000000-00-11111111-1111-1111-1111-111111111111.jpg";
        String second = base + "1761318000000-01-22222222-2222-2222-2222-222222222222.jpg";
        when(objectStorage.managedKey(anyString())).thenAnswer(call -> Optional.of(
                ((String) call.getArgument(0)).substring("https://images.example.invalid/".length())));
        tx.executeWithoutResult(status -> imageStorage.replacePropertyImages(property.getId(), List.of(first, second)));
        assertEquals(List.of(first, second), service.findOwnedById(property.getId()).getImages());
        PropertyDTO update = form(); update.setId(property.getId()); update.setImages(List.of(second, first));
        service.saveOwnedProperty(update);
        assertEquals(List.of(second, first), service.findOwnedById(property.getId()).getImages());
        tx.executeWithoutResult(status -> {
            update.setImages(List.of(first));
            service.saveOwnedProperty(update);
            status.setRollbackOnly();
        });
        assertEquals(List.of(second, first), service.findOwnedById(property.getId()).getImages());
        verify(objectStorage, never()).delete(anyString());
        clearInvocations(objectStorage);
        tx.executeWithoutResult(status -> {
            imageStorage.retire(first); // Still referenced: cleanup must preserve the object.
        });
        verify(objectStorage, never()).delete(anyString());
        update.setImages(List.of(first)); service.saveOwnedProperty(update);
        assertEquals(List.of(first), service.findOwnedById(property.getId()).getImages());
        verify(objectStorage).delete(second.substring("https://images.example.invalid/".length()));
        update.setImages(List.of(first, first));
        assertThrows(PropertyProblem.class, () -> service.saveOwnedProperty(update));
        verify(objectStorage, never()).listPropertyImages(anyInt());
    }

    @Test void overviewAggregatesOnlyTheAuthenticatedOwnersDataAndLimitsRecentLists() throws Exception {
        List<PropertyDTO> owned = new ArrayList<>();
        for (int i = 0; i < 6; i++) owned.add(create());
        tx.executeWithoutResult(status -> {
            properties.findById(owned.get(0).getId()).orElseThrow().setStatus(StatusProperty.PUBLISHED.getStatus());
            properties.findById(owned.get(1).getId()).orElseThrow().setStatus(StatusProperty.REJECTED.getStatus());
            properties.findById(owned.get(2).getId()).orElseThrow().setStatus(StatusProperty.DELETED.getStatus());
        });
        InteractionTypeEntity type = new InteractionTypeEntity(); type.setCode("OVERVIEW" + owner.getId()); type.setName("Liên hệ");
        type = interactionTypes.save(type);
        activity(owned.get(0).getId(), other, owner, type, 1);
        activity(owned.get(0).getId(), owner, other, type, 0); // Latest reply defines this group's status.
        activity(owned.get(1).getId(), other, owner, type, 1);
        activity(owned.get(1).getId(), staff, owner, type, 1);
        activity(owned.get(1).getId(), owner, owner, type, 1); // Self-interaction is excluded.
        auth(other); PropertyDTO foreign = service.saveOwnedProperty(form());
        activity(foreign.getId(), owner, other, type, 1);
        clearInvocations(objectStorage);
        mvc.perform(get("/api/secure/seller/overview").header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalProperties").value(6))
                .andExpect(jsonPath("$.data.publishedProperties").value(1))
                .andExpect(jsonPath("$.data.pendingProperties").value(3))
                .andExpect(jsonPath("$.data.rejectedProperties").value(1))
                .andExpect(jsonPath("$.data.deletedProperties").value(1))
                .andExpect(jsonPath("$.data.totalCustomers").value(3))
                .andExpect(jsonPath("$.data.waitingCustomers").value(2))
                .andExpect(jsonPath("$.data.recentProperties.length()").value(4))
                .andExpect(jsonPath("$.data.recentCustomers.length()").value(3))
                .andExpect(jsonPath("$.data.recentCustomers[0].customerId").value(staff.getId()));
        assertEquals(3, sellerCustomers.getCustomersOfSeller(owner.getUsername(), null, null, null, 1, 5).totalItems());
        verifyNoInteractions(objectStorage);
        mvc.perform(get("/api/secure/seller/overview").header("Authorization", bearer(unassigned)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalProperties").value(0))
                .andExpect(jsonPath("$.data.totalCustomers").value(0))
                .andExpect(jsonPath("$.data.waitingCustomers").value(0))
                .andExpect(jsonPath("$.data.recentCustomers.length()").value(0));
        mvc.perform(get("/api/secure/seller/overview")).andExpect(status().isUnauthorized());
    }

    void activity(Integer propertyId, UserEntity sender, UserEntity receiver, InteractionTypeEntity type, int status) {
        InteractionEntity row = new InteractionEntity(); row.setProperty(properties.getReferenceById(propertyId));
        row.setSender(sender); row.setReceiver(receiver); row.setInteractionType(type); row.setStatus(status);
        interactions.save(row);
    }

    PropertyDTO appointmentProperty() {
        PropertyDTO property = create();
        tx.executeWithoutResult(status -> properties.findById(property.getId()).orElseThrow().setStatus(StatusProperty.PUBLISHED.getStatus()));
        if (interactionTypes.findFirstByCode("MESSAGE") == null) {
            InteractionTypeEntity type = new InteractionTypeEntity(); type.setCode("MESSAGE"); type.setName("Tin nhắn"); interactionTypes.save(type);
        }
        return property;
    }
    String appointmentBody(Integer customerId, String time) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("date", java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(2).toString());
        body.put("time", time); body.put("note", "Gặp tại sảnh chính");
        if (customerId != null) body.put("customerId", customerId);
        return json.writeValueAsString(body);
    }
    long proposeAppointment(Integer propertyId, String time) throws Exception {
        liveChat.send(other.getUsername(), propertyId, new LiveChatService.SendRequest(owner.getId(), "Quan tâm hẹn xem"));
        String response = mvc.perform(post("/api/secure/properties/" + propertyId + "/appointments")
                .header("Authorization", bearer(owner)).contentType("application/json").content(appointmentBody(other.getId(), time)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.origin").value("SELLER")).andReturn().getResponse().getContentAsString();
        return json.readTree(response).path("data").path("id").asLong();
    }

    @Test void customerAppointmentAppearsInChatAndCompletesWithSupport() throws Exception {
        PropertyDTO property = appointmentProperty();
        String response = mvc.perform(post("/api/secure/properties/" + property.getId() + "/appointments")
                .header("Authorization", bearer(other)).contentType("application/json").content(appointmentBody(null, "10:30")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.data.origin").value("CUSTOMER")).andReturn().getResponse().getContentAsString();
        long id = json.readTree(response).path("data").path("id").asLong();
        String expected = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(2)
                .atTime(10, 30).atZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toInstant().toString();
        mvc.perform(get("/api/secure/chat/properties/" + property.getId() + "/messages").param("partnerId", owner.getId().toString()).header("Authorization", bearer(other)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].appointment.id").value(id))
                .andExpect(jsonPath("$.data[0].appointment.scheduledAt").value(expected));
        mvc.perform(post("/api/secure/appointments/" + id + "/response").header("Authorization", bearer(other)).contentType("application/json").content("{\"decision\":\"DECLINED\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/secure/properties/" + property.getId() + "/appointments").param("customerId", other.getId().toString()).header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(id));
        mvc.perform(post("/api/secure/seller/customers/completed").header("Authorization", bearer(owner)).contentType("application/json")
                .content("[{\"propertyId\":" + property.getId() + ",\"senderId\":" + other.getId() + "}]"))
                .andExpect(status().isOk());
        assertEquals(com.ndnt.model.enums.AppointmentStatus.COMPLETED, appointments.findById(id).orElseThrow().getStatus());
        mvc.perform(get("/api/secure/seller/customers").header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.content[0].status").value(0));
        mvc.perform(get("/api/secure/chat/properties/" + property.getId() + "/messages").param("partnerId", owner.getId().toString()).header("Authorization", bearer(other)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].appointment.status").value("COMPLETED"));
    }

    @Test void sellerAppointmentIsPrivateAndCustomerResponseIsIdempotent() throws Exception {
        PropertyDTO property = appointmentProperty(); long id = proposeAppointment(property.getId(), "11:00");
        Integer messageId = tx.execute(status -> appointments.findById(id).orElseThrow().getMessage().getId());
        mvc.perform(post("/api/secure/interactions").header("Authorization", bearer(other)).contentType("application/json")
                .content("{\"id\":" + messageId + ",\"message\":\"Đã hoàn tất\",\"status\":0}"))
                .andExpect(status().isConflict());
        for (UserEntity forbidden : List.of(owner, staff, admin)) {
            mvc.perform(post("/api/secure/appointments/" + id + "/response").header("Authorization", bearer(forbidden)).contentType("application/json").content("{\"decision\":\"ACCEPTED\"}"))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/secure/properties/" + property.getId() + "/appointments").param("customerId", other.getId().toString()).header("Authorization", bearer(staff)))
                .andExpect(status().isForbidden());
        long before = interactions.count();
        for (int repeat = 0; repeat < 2; repeat++) {
            mvc.perform(post("/api/secure/appointments/" + id + "/response").header("Authorization", bearer(other)).contentType("application/json").content("{\"decision\":\"ACCEPTED\"}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("ACCEPTED"));
        }
        assertEquals(before + 1, interactions.count());
        mvc.perform(post("/api/secure/appointments/" + id + "/response").header("Authorization", bearer(other)).contentType("application/json").content("{\"decision\":\"DECLINED\"}"))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/secure/chat/properties/" + property.getId() + "/context").param("partnerId", other.getId().toString()).header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.sellerId").value(owner.getId()));
    }

    @Test void pendingAppointmentBlocksCompletionAndDeclineOrExpiryCanCloseSupport() throws Exception {
        PropertyDTO property = appointmentProperty(); long id = proposeAppointment(property.getId(), "12:00");
        String completion = "[{\"propertyId\":" + property.getId() + ",\"senderId\":" + other.getId() + "}]";
        mvc.perform(post("/api/secure/seller/customers/completed").header("Authorization", bearer(owner)).contentType("application/json").content(completion))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/secure/appointments/" + id + "/response").header("Authorization", bearer(other)).contentType("application/json").content("{\"decision\":\"DECLINED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("DECLINED"));
        mvc.perform(post("/api/secure/seller/customers/completed").header("Authorization", bearer(owner)).contentType("application/json").content(completion))
                .andExpect(status().isOk());
        assertEquals(com.ndnt.model.enums.AppointmentStatus.DECLINED, appointments.findById(id).orElseThrow().getStatus());
        long expired = proposeAppointment(property.getId(), "13:00");
        tx.executeWithoutResult(status -> appointments.findById(expired).orElseThrow().setScheduledAt(Instant.now().minusSeconds(60)));
        mvc.perform(post("/api/secure/appointments/" + expired + "/response").header("Authorization", bearer(other)).contentType("application/json").content("{\"decision\":\"ACCEPTED\"}"))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/secure/properties/" + property.getId() + "/appointments").header("Authorization", bearer(other)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[1].status").value("EXPIRED"));
        mvc.perform(post("/api/secure/interactions/completed").header("Authorization", bearer(owner)).contentType("application/json").content(completion))
                .andExpect(status().isOk());
        assertEquals(com.ndnt.model.enums.AppointmentStatus.EXPIRED, appointments.findById(expired).orElseThrow().getStatus());
    }

    @Test void appointmentRejectsPastDuplicateHiddenListingAndForgedCustomer() throws Exception {
        PropertyDTO hidden = create();
        mvc.perform(post("/api/secure/properties/" + hidden.getId() + "/appointments").header("Authorization", bearer(other)).contentType("application/json").content(appointmentBody(null, "10:30")))
                .andExpect(status().isNotFound());
        PropertyDTO property = appointmentProperty();
        String path = "/api/secure/properties/" + property.getId() + "/appointments";
        mvc.perform(post(path).contentType("application/json").content(appointmentBody(null, "10:30"))).andExpect(status().isUnauthorized());
        mvc.perform(post(path).header("Authorization", bearer(other)).contentType("application/json").content(appointmentBody(staff.getId(), "10:30"))).andExpect(status().isForbidden());
        mvc.perform(post(path).header("Authorization", bearer(other)).contentType("application/json").content("{\"date\":\"2020-01-01\",\"time\":\"10:30\"}")).andExpect(status().isUnprocessableEntity());
        mvc.perform(post(path).header("Authorization", bearer(other)).contentType("application/json").content("{\"date\":\"invalid\",\"time\":\"10:30\"}")).andExpect(status().isBadRequest());
        mvc.perform(post(path).header("Authorization", bearer(other)).contentType("application/json").content(appointmentBody(null, "10:30"))).andExpect(status().isOk());
        mvc.perform(post(path).header("Authorization", bearer(other)).contentType("application/json").content(appointmentBody(null, "10:30"))).andExpect(status().isConflict());
    }

    @Test void concurrentOppositeAppointmentResponsesCommitOnlyOneDecision() throws Exception {
        PropertyDTO property = appointmentProperty(); long id = proposeAppointment(property.getId(), "14:00");
        long before = interactions.count(); CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (String decision : List.of("ACCEPTED", "DECLINED")) results.add(pool.submit(() -> {
                start.await();
                try { appointmentService.respond(other.getUsername(), id, decision); return 200; }
                catch (PropertyProblem problem) { return problem.getStatus(); }
            }));
            start.countDown();
            List<Integer> statuses = new ArrayList<>(); for (Future<Integer> result : results) statuses.add(result.get(15, TimeUnit.SECONDS));
            Collections.sort(statuses); assertEquals(List.of(200, 409), statuses);
            assertEquals(before + 1, interactions.count());
        } finally { pool.shutdownNow(); }
    }

    @Test void adminTemplatesRenderUnderRealSecurity() throws Exception {
        PropertyDTO property=create(); assign(property.getId());
        String createHtml=mvc.perform(get("/admin/properties-edit").with(user(admin.getUsername()).roles("ADMIN")))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var createOwner=java.util.regex.Pattern.compile("<select\\b(?=[^>]*\\bid=\"userId\")[^>]*>").matcher(createHtml);
        assertTrue(createOwner.find()); assertFalse(createOwner.group().contains("disabled"));
        String editHtml=mvc.perform(get("/admin/properties-edit-"+property.getId()).with(user(staff.getUsername()).roles("STAFF")))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var editOwner=java.util.regex.Pattern.compile("<select\\b(?=[^>]*\\bid=\"userId\")[^>]*>").matcher(editHtml);
        assertTrue(editOwner.find()); assertTrue(editOwner.group().contains("disabled"));
        assertTrue(editHtml.contains("id=\"approve-property\""));
        assertTrue(editHtml.contains("id=\"reject-dialog\""));
        assertTrue(editHtml.contains("src=\"/js/property-approval.js\""));
        mvc.perform(get("/js/property-approval.js").with(user(staff.getUsername()).roles("STAFF")))
            .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("PropertyApproval")));
        auth(staff); service.createOrUpdateProperty(decision(property,StatusProperty.REJECTED.getStatus(),"Lý do kiểm thử tích hợp"));
        String rejectedHtml=mvc.perform(get("/admin/properties-edit-"+property.getId()).with(user(staff.getUsername()).roles("STAFF")))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(rejectedHtml.contains("Lý do từ chối: Lý do kiểm thử tích hợp"));
        assertFalse(rejectedHtml.contains("id=\"approve-property\""));
    }

    @Test void concurrentDeliveriesSendOneApplicationEvent() throws Exception {
        PropertyDTO property=create(); var event=event(property.getId(),"RECEIVED");
        ExecutorService pool=Executors.newFixedThreadPool(2); CountDownLatch start=new CountDownLatch(1);
        CountDownLatch entered=new CountDownLatch(1), release=new CountDownLatch(1);
        doAnswer(invocation -> { entered.countDown(); assertTrue(release.await(5,TimeUnit.SECONDS)); return null; }).when(mailer).send(any());
        try {
            Callable<Void> task=() -> { start.await(); delivery.deliver(event.getId()); return null; };
            var a=pool.submit(task); var b=pool.submit(task); start.countDown();
            assertTrue(entered.await(5,TimeUnit.SECONDS)); release.countDown();
            a.get(20,TimeUnit.SECONDS); b.get(20,TimeUnit.SECONDS); verify(mailer,times(1)).send(any());
            assertEquals(1,events.findById(event.getId()).orElseThrow().getAttempts());
        } finally { release.countDown(); pool.shutdownNow(); }
    }

    @Test void concurrentSameAndConflictingDecisionsHaveOneReviewEvent() throws Exception {
        PropertyDTO property=create(); assign(property.getId());
        ExecutorService pool=Executors.newFixedThreadPool(2); CountDownLatch start=new CountDownLatch(1);
        try {
            Callable<Integer> approve=() -> { start.await(); auth(staff); try {
                PropertyDTO request=form(); request.setId(property.getId()); request.setStatus(StatusProperty.PUBLISHED.getStatus());
                service.createOrUpdateProperty(request); return 200;
            } catch(PropertyProblem ex) { return ex.getStatus(); } finally { SecurityContextHolder.clearContext(); } };
            Future<Integer> a=pool.submit(approve), b=pool.submit(approve); start.countDown();
            assertEquals(200,a.get(20,TimeUnit.SECONDS)); assertEquals(200,b.get(20,TimeUnit.SECONDS));
            assertEquals(2,events.countByPropertyId(property.getId()));
            PropertyDTO next=create(); assign(next.getId()); CountDownLatch race=new CountDownLatch(1);
            List<Future<Integer>> results=new ArrayList<>();
            for(String status:List.of(StatusProperty.PUBLISHED.getStatus(),StatusProperty.REJECTED.getStatus())) {
                results.add(pool.submit(() -> { race.await(); auth(staff); try {
                    PropertyDTO request=form(); request.setId(next.getId()); request.setStatus(status); request.setRejectionReason("Thiếu hồ sơ");
                    service.createOrUpdateProperty(request); return 200;
                } catch(PropertyProblem ex) { return ex.getStatus(); } finally { SecurityContextHolder.clearContext(); } }));
            }
            race.countDown(); List<Integer> codes=new ArrayList<>(); for(var future:results) codes.add(future.get(20,TimeUnit.SECONDS));
            assertTrue(codes.contains(200)); assertTrue(codes.contains(409)); assertEquals(2,events.countByPropertyId(next.getId()));
        } finally { pool.shutdownNow(); }
    }
}
