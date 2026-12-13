package com.example.demo;

import com.example.demo.service.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.example.demo.TestTokens.tokenFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.admin.username=auth03-fixture-leader")
@AutoConfigureMockMvc
class AccountAdministrationHttpTests {
    private static final String API = "/api/admin/users";
    private static final String LEADER = "auth03-fixture-leader";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtService jwt;
    @Autowired private ObjectMapper json;

    private final List<Long> users = new ArrayList<>();
    private final List<Long> residents = new ArrayList<>();
    private final List<Long> apartments = new ArrayList<>();
    private final List<Long> households = new ArrayList<>();
    private String fixture;
    private String admin;
    private String leader;
    private String residentToken;
    private String residentName;
    private long leaderId;
    private long adminId;
    private long residentId;
    private long accountId;

    @BeforeEach
    void setUp() {
        fixture = "auth03-" + UUID.randomUUID().toString().substring(0, 10);
        leaderId = account(LEADER, "ADMIN", null);
        adminId = account(fixture + "-admin", "ADMIN", null);
        residentName = fixture + "-resident";
        residentId = resident(residentName);
        accountId = account(residentName, "USER", residentId);
        leader = tokenFor(jwt, jdbc, LEADER, "ROLE_ADMIN");
        admin = tokenFor(jwt, jdbc, fixture + "-admin", "ROLE_ADMIN");
        residentToken = tokenFor(jwt, jdbc, residentName, "ROLE_USER");
    }

    @AfterEach
    void cleanUp() {
        users.forEach(id -> jdbc.update("DELETE FROM users WHERE id=?", id));
        households.forEach(id -> {
            jdbc.update("DELETE FROM memberships WHERE household_id=?", id);
            jdbc.update("DELETE FROM households WHERE id=?", id);
        });
        residents.forEach(id -> {
            jdbc.update("DELETE FROM apartment_residents WHERE resident_id=?", id);
            jdbc.update("DELETE FROM resident_apartment_numbers WHERE resident_id=?", id);
            jdbc.update("DELETE FROM residents WHERE id=?", id);
        });
        apartments.forEach(id -> jdbc.update("DELETE FROM apartments WHERE id=?", id));
    }

    @Test
    void adminSearchUsesSafeDtoAndRoutesEnforceAuthenticationAndRole() throws Exception {
        mvc.perform(get(API)).andExpect(status().isUnauthorized());
        mvc.perform(get(API).header("Authorization", "Bearer invalid-fixture-token")).andExpect(status().isUnauthorized());
        mvc.perform(bearer(get(API), residentToken)).andExpect(status().isForbidden());
        mvc.perform(bearer(get("/api/residents/admin/filter"), residentToken)).andExpect(status().isForbidden());
        mvc.perform(bearer(get("/api/admin/apartments"), residentToken)).andExpect(status().isForbidden());
        mvc.perform(bearer(get("/api/bills/list"), residentToken)).andExpect(status().isForbidden());
        mvc.perform(bearer(get("/admin/home"), residentToken)).andExpect(status().isForbidden());
        mvc.perform(bearer(get(API).param("q", residentName.toUpperCase()).param("active", "true"), admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value(residentName))
                .andExpect(jsonPath("$[0].canEdit").value(true))
                .andExpect(jsonPath("$[0].password").doesNotExist());
        mvc.perform(bearer(get(API + "/resident-info/" + accountId), admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void statusChangesKeepLinksAndRejectPreviouslyIssuedTokenWhileDisabled() throws Exception {
        apartment(fixture + "-home", residentId);
        mvc.perform(bearer(get("/api/user/home"), residentToken)).andExpect(status().isOk());
        mvc.perform(bearer(post(API + "/delete/" + accountId), admin)).andExpect(status().isOk());
        mvc.perform(bearer(get("/api/user/home"), residentToken)).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("SELECT activation FROM users WHERE id=?", Boolean.class, accountId)).isFalse();
        assertThat(jdbc.queryForObject("SELECT resident_id FROM users WHERE id=?", Long.class, accountId)).isEqualTo(residentId);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM resident_apartment_numbers WHERE resident_id=?",
                Integer.class, residentId)).isEqualTo(1);
        mvc.perform(bearer(post(API + "/activate/" + accountId), admin)).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT activation FROM users WHERE id=?", Boolean.class, accountId)).isTrue();
    }

    @Test
    void roleChangesRequireConfiguredAdminAndInvalidBatchIsAtomic() throws Exception {
        write(admin, API + "/edit/" + accountId, Map.of("role", "ADMIN")).andExpect(status().isForbidden());
        write(residentToken, API + "/edit/" + accountId, Map.of("role", "ADMIN")).andExpect(status().isForbidden());
        write(leader, API + "/edit/" + accountId, Map.of("role", "INVALID")).andExpect(status().isBadRequest());
        write(admin, API + "/batch/deactivate", Map.of("ids", List.of(accountId, leaderId)))
                .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT activation FROM users WHERE id=?", Boolean.class, accountId)).isTrue();
        mvc.perform(bearer(post(API + "/deactivate/" + adminId), leader)).andExpect(status().isOk());
        mvc.perform(bearer(post(API + "/deactivate/" + leaderId), leader)).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT activation FROM users WHERE id=?", Boolean.class, leaderId)).isTrue();
        write(leader, API + "/edit/" + accountId, Map.of("role", "ADMIN")).andExpect(status().isOk());
        mvc.perform(bearer(get("/api/user/home"), residentToken)).andExpect(status().isUnauthorized());
        mvc.perform(bearer(get(API), tokenFor(jwt, jdbc, residentName, "ROLE_ADMIN"))).andExpect(status().isOk());
    }

    @Test
    void createsOnlyCredentialsForAnExistingResidentAndRejectsDuplicateLinks() throws Exception {
        long profile = resident("Nguyễn Văn An");
        String username = fixture + "-linked";
        try {
            write(admin, API + "/add", Map.of("name", username)).andExpect(status().isBadRequest());
            write(admin, API + "/add", Map.of("residentId", profile, "name", username,
                    "password", "Fixture#2947", "role", "USER")).andExpect(status().isOk());
            write(admin, API + "/add", Map.of("residentId", profile, "name", username + "-two",
                    "password", "Fixture#2947", "role", "USER")).andExpect(status().isConflict());
            long linked = jdbc.queryForObject("SELECT id FROM users WHERE resident_id=?", Long.class, profile);
            write(leader, API + "/edit/" + linked, Map.of("fullName", "Tên từ giao diện cũ",
                    "apartmentNumbers", List.of("FAKE"), "role", "USER")).andExpect(status().isOk());
            assertThat(jdbc.queryForObject("SELECT full_name FROM residents WHERE id=?", String.class, profile))
                    .isEqualTo("Nguyễn Văn An");
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM resident_apartment_numbers WHERE resident_id=?",
                    Integer.class, profile)).isZero();
        } finally {
            jdbc.update("DELETE FROM users WHERE resident_id=?", profile);
        }
    }

    @Test
    void residentCanOnlySeeOwnProfileAndAuthorizedApartment() throws Exception {
        long neighbour = resident(fixture + "-neighbour");
        String home = fixture + "-one";
        String other = fixture + "-two";
        long homeId = apartment(home, residentId);
        apartment(other, neighbour);
        jdbc.update("INSERT INTO apartment_residents (apartment_id,resident_id) VALUES (?,?)", homeId, neighbour);

        mvc.perform(bearer(get("/api/user/apartment-detail").param("apartmentNumber", home), residentToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.residents.length()").value(1))
                .andExpect(jsonPath("$.residents[0].fullName").value(residentName))
                .andExpect(jsonPath("$.apartment.residentIds").doesNotExist());
        mvc.perform(bearer(get("/api/user/apartment-detail").param("apartmentNumber", other), residentToken))
                .andExpect(status().isForbidden());
        write(residentToken, "/api/user/change-password", Map.of("userId", leaderId))
                .andExpect(status().isForbidden());
    }

    @Test
    void currentV3MembershipOverridesLegacyApartmentLink() throws Exception {
        String legacy = fixture + "-legacy";
        String current = fixture + "-current";
        apartment(legacy, residentId);
        long currentId = apartment(current, residentId);
        long household = insert("INSERT INTO households (apartment_id,household_code,start_date) VALUES (?,?,'2000-01-01')",
                currentId, fixture);
        households.add(household);
        jdbc.update("""
                INSERT INTO memberships (household_id,resident_id,relationship_to_head,is_head,is_primary,start_date)
                VALUES (?,?,'SELF',1,1,'2000-01-01')
                """, household, residentId);

        mvc.perform(bearer(get("/api/user/home"), residentToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.resident.apartmentNumbers.length()").value(1))
                .andExpect(jsonPath("$.resident.apartmentNumbers[0]").value(current));
        mvc.perform(bearer(get("/api/user/apartment-detail").param("apartmentNumber", current), residentToken))
                .andExpect(status().isOk());
        mvc.perform(bearer(get("/api/user/apartment-detail").param("apartmentNumber", legacy), residentToken))
                .andExpect(status().isForbidden());
    }

    private ResultActions write(String token, String url, Map<String, Object> body) throws Exception {
        return mvc.perform(bearer(post(url), token).contentType(APPLICATION_JSON)
                .content(json.writeValueAsBytes(body)));
    }

    private static MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, String token) {
        return request.header("Authorization", "Bearer " + token);
    }

    private long account(String name, String role, Long resident) {
        long id = insert("INSERT INTO users (name,password,role,activation,resident_id) VALUES (?,? ,?,1,?)",
                name, "fixture-not-used-for-login", role, resident);
        users.add(id);
        return id;
    }

    private long resident(String name) {
        long id = insert("INSERT INTO residents (full_name,email) VALUES (?,?)", name, name + "@example.invalid");
        residents.add(id);
        return id;
    }

    private long apartment(String name, long resident) {
        long id = insert("INSERT INTO apartments (apartment_number,room_number) VALUES (?,'101')", name);
        apartments.add(id);
        jdbc.update("INSERT INTO resident_apartment_numbers (resident_id,apartment_number) VALUES (?,?)", resident, name);
        jdbc.update("INSERT INTO apartment_residents (apartment_id,resident_id) VALUES (?,?)", id, resident);
        return id;
    }

    private long insert(String sql, Object... values) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int index = 0; index < values.length; index++) {
                statement.setObject(index + 1, values[index]);
            }
            return statement;
        }, keys);
        return keys.getKey().longValue();
    }
}
