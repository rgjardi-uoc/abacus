package com.abacus.budget;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.abacus.budget.application.port.out.WorkforceClient;
import com.abacus.budget.domain.BudgetError;
import com.abacus.budget.domain.BudgetException;
import com.abacus.budget.domain.BudgetLine;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DefaultOAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Import(BudgetIntegrationTest.FixedClockConfiguration.class)
class BudgetIntegrationTest {

    private static final String BUDGETS = "/api/budgets";
    private static final String SETTINGS = "/api/admin/cost-settings";
    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-31T23:30:00Z");

    @Container
    static final PostgreSQLContainer<?> DATABASE = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("budget").withUsername("abacus_budget").withPassword("integration_password");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    JdbcTemplate jdbc;
    @MockitoBean
    OpaqueTokenIntrospector introspector;
    @MockitoBean
    WorkforceClient workforce;

    @BeforeEach
    void resetBudgets() {
        jdbc.update("DELETE FROM budget_lines");
        jdbc.update("DELETE FROM budgets");
        jdbc.execute("TRUNCATE TABLE cost_settings RESTART IDENTITY");
        jdbc.update("INSERT INTO cost_settings (employer_contribution_percentage) VALUES (30.00)");
        when(introspector.introspect("rrhh-token")).thenReturn(principal("RRHH"));
        when(introspector.introspect("admin-token")).thenReturn(principal("ADMIN"));
        when(introspector.introspect("invalid-token"))
                .thenThrow(new BadOpaqueTokenException("The access token is invalid or inactive."));
        when(workforce.getEmployees(anyString())).thenReturn(List.of(employee(1L, 10L, "30000.00", "2000.00", "100.00")));
    }

    @Test
    void anonymousAndInvalidBearerRequestsCannotReadOrCreateBudgets() throws Exception {
        mvc.perform(get(BUDGETS)).andExpect(status().isUnauthorized());
        mvc.perform(post(BUDGETS).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(budgetBody(2027, "50000.00"))))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(BUDGETS).header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
        assertNoBudgetStored();
        verifyNoInteractions(workforce);
    }

    @ParameterizedTest
    @ValueSource(strings = {"RRHH", "ADMIN"})
    void bothRolesCreateAndReadACompleteImmutableBudget(String role) throws Exception {
        JsonNode created = read(postJson(BUDGETS, budgetBody(2027, "50000.00"), role)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.budgetYear").value(2027))
                .andExpect(jsonPath("$.createdByUserId").value(42))
                .andExpect(jsonPath("$.employeeCount").value(1)));
        long id = created.path("id").longValue();
        assertThat(created.path("id").isIntegralNumber()).isTrue();
        assertThat(id).isPositive();
        assertThat(created.path("totalAnnualCost").decimalValue()).isEqualByComparingTo("41600.00");
        assertThat(created.path("margin").decimalValue()).isEqualByComparingTo("8400.00");
        assertThat(created.path("monthlyCosts")).hasSize(12);
        assertThat(created.path("departments")).hasSize(1);
        assertThat(created.path("employees")).hasSize(1);
        assertThat(created.path("createdAt").asText()).isNotBlank();
        assertReconciled(created);

        JsonNode saved = read(request(get(BUDGETS + "/" + id), role).andExpect(status().isOk()));
        assertThat(saved).isEqualTo(created);
        request(get(BUDGETS), role).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].budgetYear").value(2027));
        assertThat(jdbc.queryForObject("SELECT created_by_user_id FROM budgets WHERE id = ?", Long.class, id))
                .isEqualTo(42L);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM budget_lines WHERE budget_id = ?", Integer.class, id))
                .isEqualTo(1);
        verify(workforce).getEmployees(token(role));
    }

    @Test
    void snapshotDoesNotChangeWhenWorkforceOrCurrentContributionChanges() throws Exception {
        JsonNode original = createBudget(2027, "50000.00");
        long id = original.path("id").longValue();
        when(workforce.getEmployees(anyString())).thenReturn(List.of(new BudgetLine(
                1L, "Nombre corregido", 20L, "Departamento cambiado", amount("90000.00"), BigDecimal.ZERO,
                amount("100.00"), LocalDate.of(2020, 1, 1), null)));
        putJson(SETTINGS, Map.of("employerContributionPercentage", "32.00"), "ADMIN")
                .andExpect(status().isOk());
        clearInvocations(workforce);

        JsonNode historical = read(request(get(BUDGETS + "/" + id), "RRHH").andExpect(status().isOk()));

        assertThat(historical).isEqualTo(original);
        assertThat(historical.path("appliedEmployerContributionPercentage").decimalValue()).isEqualByComparingTo("30.00");
        assertThat(historical.path("employees").get(0).path("employeeFullName").asText()).isEqualTo("Empleado 1");
        assertThat(historical.path("departments").get(0).path("departmentName").asText()).isEqualTo("Departamento 10");
        verifyNoInteractions(workforce);

        JsonNode next = createBudget(2028, "150000.00");
        assertThat(next.path("appliedEmployerContributionPercentage").decimalValue()).isEqualByComparingTo("32.00");
        assertThat(next.path("totalAnnualCost").decimalValue()).isEqualByComparingTo("118800.00");
        assertThat(next.path("employees").get(0).path("employeeFullName").asText()).isEqualTo("Nombre corregido");
        assertThat(jdbc.queryForObject("SELECT department_name FROM budget_lines WHERE budget_id = ?", String.class, id))
                .isEqualTo("Departamento 10");
    }

    @Test
    void budgetYearsAreUniqueAndListedInDescendingOrder() throws Exception {
        createBudget(2025, "50000.00");
        createBudget(2027, "50000.00");

        postJson(BUDGETS, budgetBody(2027, "60000.00"), "RRHH")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("BUDGET_YEAR_EXISTS"));
        request(get(BUDGETS), "RRHH").andExpect(status().isOk())
                .andExpect(jsonPath("$[0].budgetYear").value(2027))
                .andExpect(jsonPath("$[1].budgetYear").value(2025));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM budgets", Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM budget_lines", Integer.class)).isEqualTo(2);
    }

    @Test
    void noActivityRejectsCreationButAllowsAnEmptyCurrentEstimate() throws Exception {
        when(workforce.getEmployees(anyString())).thenReturn(List.of(
                new BudgetLine(1L, "Baja anterior", 10L, "Departamento", amount("1200"), BigDecimal.ZERO,
                        amount("100"), LocalDate.of(2020, 1, 1), LocalDate.of(2026, 12, 31)),
                new BudgetLine(2L, "Alta posterior", 10L, "Departamento", amount("1200"), BigDecimal.ZERO,
                        amount("100"), LocalDate.of(2028, 1, 1), null)));

        postJson(BUDGETS, budgetBody(2027, "50000.00"), "RRHH")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NO_EMPLOYEES_FOR_YEAR"));
        JsonNode preview = read(request(get(BUDGETS + "/current-costs"), "RRHH").andExpect(status().isOk()));
        assertThat(preview.path("budgetYear").intValue()).isEqualTo(2027);
        assertThat(preview.path("totalAnnualCost").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(preview.path("employees")).isEmpty();
        assertThat(preview.path("monthlyCosts")).hasSize(12);
        assertNoBudgetStored();
    }

    @Test
    void employeeWithZeroCostStillProducesANonemptyBudget() throws Exception {
        when(workforce.getEmployees(anyString())).thenReturn(List.of(employee(1L, 10L, "1200", "0", "0")));

        JsonNode created = createBudget(2027, "1.00");

        assertThat(created.path("totalAnnualCost").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(created.path("employeeCount").intValue()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM budget_lines", Integer.class)).isEqualTo(1);
        assertReconciled(created);
    }

    @Test
    void exceedingTheAnnualLimitIsReportedAsANegativeMarginWithoutRejectingTheBudget() throws Exception {
        JsonNode created = createBudget(2027, "1.00");

        assertThat(created.path("totalAnnualCost").decimalValue()).isEqualByComparingTo("41600.00");
        assertThat(created.path("margin").decimalValue()).isEqualByComparingTo("-41599.00");
    }

    @Test
    void snapshotIncludesFutureAndHistoricalEmployeesThatOverlapTheExercise() throws Exception {
        when(workforce.getEmployees(anyString())).thenReturn(List.of(
                new BudgetLine(1L, "Incorporación futura", 10L, "Departamento", amount("1200"), BigDecimal.ZERO,
                        amount("100"), LocalDate.of(2027, 12, 31), LocalDate.of(2027, 12, 31)),
                new BudgetLine(2L, "Baja del ejercicio", 10L, "Departamento", amount("1200"), BigDecimal.ZERO,
                        amount("100"), LocalDate.of(2020, 1, 1), LocalDate.of(2027, 1, 1)),
                new BudgetLine(3L, "Baja anterior", 10L, "Departamento", amount("1200"), BigDecimal.ZERO,
                        amount("100"), LocalDate.of(2020, 1, 1), LocalDate.of(2026, 12, 31)),
                new BudgetLine(4L, "Alta posterior", 10L, "Departamento", amount("1200"), BigDecimal.ZERO,
                        amount("100"), LocalDate.of(2028, 1, 1), null)));

        JsonNode created = createBudget(2027, "50000.00");

        List<Long> employees = new ArrayList<>();
        created.path("employees").forEach(employee -> employees.add(employee.path("employeeId").longValue()));
        assertThat(employees).containsExactlyInAnyOrder(1L, 2L);
        assertThat(created.path("totalAnnualCost").decimalValue()).isEqualByComparingTo("8.38");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM budget_lines", Integer.class)).isEqualTo(2);
        assertReconciled(created);
    }

    @Test
    void missingContributionPreventsCreationWithoutCallingWorkforce() throws Exception {
        jdbc.update("DELETE FROM cost_settings");

        postJson(BUDGETS, budgetBody(2027, "50000.00"), "RRHH")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COST_SETTINGS_NOT_CONFIGURED"));
        request(get(BUDGETS + "/preparation"), "RRHH")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COST_SETTINGS_NOT_CONFIGURED"));
        request(get(SETTINGS), "ADMIN").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COST_SETTINGS_NOT_CONFIGURED"));
        assertNoBudgetStored();
        verifyNoInteractions(workforce);
    }

    @Test
    void unavailableWorkforceNeverLeavesAPartialBudget() throws Exception {
        when(workforce.getEmployees(anyString()))
                .thenThrow(new BudgetException(BudgetError.WORKFORCE_UNAVAILABLE, "Workforce is unavailable."));

        postJson(BUDGETS, budgetBody(2027, "50000.00"), "RRHH")
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("WORKFORCE_UNAVAILABLE"));
        request(get(BUDGETS + "/current-costs"), "RRHH").andExpect(status().isServiceUnavailable());
        assertNoBudgetStored();
    }

    @ParameterizedTest
    @MethodSource("invalidBudgetFields")
    void invalidBudgetFieldsAreRejectedWithoutRoundingOrPersisting(String field, Object value) throws Exception {
        Map<String, Object> body = budgetBody(2027, "50000.00");
        body.put(field, value);

        postJson(BUDGETS, body, "RRHH").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertNoBudgetStored();
        verifyNoInteractions(workforce);
    }

    @ParameterizedTest
    @ValueSource(strings = {"createdByUserId", "appliedEmployerContributionPercentage", "id"})
    void creationRejectsClientSuppliedServerFields(String field) throws Exception {
        Map<String, Object> body = budgetBody(2027, "50000.00");
        body.put(field, 99L);

        postJson(BUDGETS, body, "RRHH").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertNoBudgetStored();
    }

    @Test
    void maximumSupportedYearAndAnnualLimitAreAccepted() throws Exception {
        JsonNode created = createBudget(999999999, "999999999999.99");

        assertThat(created.path("budgetYear").intValue()).isEqualTo(999999999);
        assertThat(created.path("annualCostLimit").decimalValue()).isEqualByComparingTo("999999999999.99");
        assertThat(created.path("totalAnnualCost").decimalValue()).isEqualByComparingTo("41600.00");
    }

    @Test
    void totalBeyondTheDatabasePrecisionIsRejectedBeforePersisting() throws Exception {
        jdbc.update("UPDATE cost_settings SET employer_contribution_percentage = 100.00 WHERE id = 1");
        List<BudgetLine> expensive = LongStream.rangeClosed(1, 26)
                .mapToObj(id -> employee(id, 10L, "9999999999.99", "9999999999.99", "100.00")).toList();
        when(workforce.getEmployees(anyString())).thenReturn(expensive);

        postJson(BUDGETS, budgetBody(2027, "999999999999.99"), "RRHH")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COST_TOTAL_TOO_LARGE"));
        assertNoBudgetStored();
    }

    @Test
    void fullNamesAtTheValidWorkforceBoundaryFitTheSnapshot() throws Exception {
        String fullName = "Á".repeat(80) + " " + "Ñ".repeat(140);
        when(workforce.getEmployees(anyString())).thenReturn(List.of(new BudgetLine(
                1L, fullName, 10L, "Departamento", amount("1200"), BigDecimal.ZERO, amount("100"),
                LocalDate.of(2020, 1, 1), null)));

        JsonNode created = createBudget(2027, "50000.00");

        assertThat(created.path("employees").get(0).path("employeeFullName").asText()).isEqualTo(fullName);
        assertThat(jdbc.queryForObject("SELECT employee_full_name FROM budget_lines", String.class)).isEqualTo(fullName);
    }

    @Test
    void rrhhCanReadPreparationButCannotManageContribution() throws Exception {
        request(get(BUDGETS + "/preparation"), "RRHH").andExpect(status().isOk())
                .andExpect(jsonPath("$.currentYear").value(2027))
                .andExpect(jsonPath("$.employerContributionPercentage").value(30.00));
        request(get(SETTINGS), "RRHH").andExpect(status().isForbidden());
        putJson(SETTINGS, Map.of("employerContributionPercentage", "32.00"), "RRHH")
                .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT employer_contribution_percentage FROM cost_settings", BigDecimal.class))
                .isEqualByComparingTo("30.00");
        verifyNoInteractions(workforce);
    }

    @Test
    void adminCanUpdateTheExistingContributionWithoutCreatingAnotherSetting() throws Exception {
        request(get(SETTINGS), "ADMIN").andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1));
        JsonNode updated = read(putJson(SETTINGS, Map.of("employerContributionPercentage", "32.50"), "ADMIN")
                .andExpect(status().isOk()));

        assertThat(updated.path("employerContributionPercentage").decimalValue()).isEqualByComparingTo("32.50");
        assertThat(updated.path("updatedAt").asText()).isNotBlank();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cost_settings", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT employer_contribution_percentage FROM cost_settings", BigDecimal.class))
                .isEqualByComparingTo("32.50");
    }

    @ParameterizedTest
    @MethodSource("invalidContributions")
    void invalidContributionIsRejectedWithoutDatabaseRounding(String value) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("employerContributionPercentage", value);

        putJson(SETTINGS, body, "ADMIN").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(jdbc.queryForObject("SELECT employer_contribution_percentage FROM cost_settings", BigDecimal.class))
                .isEqualByComparingTo("30.00");
    }

    @Test
    void currentEstimatesReadLiveDataWithoutSavingOrChangingABudget() throws Exception {
        when(workforce.getEmployees(anyString())).thenReturn(List.of(employee(1L, 10L, "1200", "0", "100")));
        JsonNode first = read(request(get(BUDGETS + "/current-costs"), "RRHH").andExpect(status().isOk()));
        assertThat(first.path("budgetYear").intValue()).isEqualTo(2027);
        assertThat(first.path("totalAnnualCost").decimalValue()).isEqualByComparingTo("1560.00");

        when(workforce.getEmployees(anyString())).thenReturn(List.of(employee(1L, 10L, "2400", "0", "100")));
        jdbc.update("UPDATE cost_settings SET employer_contribution_percentage = 32.00 WHERE id = 1");
        JsonNode second = read(request(get(BUDGETS + "/current-costs"), "RRHH").andExpect(status().isOk()));

        assertThat(second.path("totalAnnualCost").decimalValue()).isEqualByComparingTo("3168.00");
        assertReconciled(second);
        assertNoBudgetStored();
        verify(workforce, times(2)).getEmployees("rrhh-token");
    }

    @Test
    void missingBudgetsAndInvalidIdentifiersHaveExplicitErrors() throws Exception {
        request(get(BUDGETS + "/" + Long.MAX_VALUE), "RRHH").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BUDGET_NOT_FOUND"));
        for (String id : List.of("0", "-1", "1.5", "not-a-number")) {
            request(get(BUDGETS + "/" + id), "RRHH").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
        verifyNoInteractions(workforce);
    }

    @Test
    void savedBudgetsExposeNoUpdateOrDeleteOperation() throws Exception {
        JsonNode original = createBudget(2027, "50000.00");
        String path = BUDGETS + "/" + original.path("id").longValue();

        putJson(path, budgetBody(2028, "1.00"), "ADMIN").andExpect(status().is4xxClientError());
        request(delete(path), "ADMIN").andExpect(status().is4xxClientError());
        JsonNode saved = read(request(get(path), "RRHH").andExpect(status().isOk()));
        assertThat(saved).isEqualTo(original);
    }

    private JsonNode createBudget(int year, String limit) throws Exception {
        return read(postJson(BUDGETS, budgetBody(year, limit), "RRHH").andExpect(status().isCreated()));
    }

    private ResultActions postJson(String path, Object body, String role) throws Exception {
        return request(post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body)), role);
    }

    private ResultActions putJson(String path, Object body, String role) throws Exception {
        return request(put(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body)), role);
    }

    private ResultActions request(MockHttpServletRequestBuilder request, String role) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token(role)));
    }

    private JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private void assertNoBudgetStored() {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM budgets", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM budget_lines", Integer.class)).isZero();
    }

    private static Map<String, Object> budgetBody(int year, String limit) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("budgetYear", year);
        body.put("annualCostLimit", limit);
        return body;
    }

    private static BudgetLine employee(Long id, Long departmentId, String salary, String supplements, String workload) {
        return new BudgetLine(id, "Empleado " + id, departmentId, "Departamento " + departmentId,
                amount(salary), amount(supplements), amount(workload), LocalDate.of(2020, 1, 1), null);
    }

    private static BigDecimal amount(String value) {
        return new BigDecimal(value);
    }

    private static String token(String role) {
        return role.equals("ADMIN") ? "admin-token" : "rrhh-token";
    }

    private static OAuth2AuthenticatedPrincipal principal(String role) {
        return new DefaultOAuth2AuthenticatedPrincipal("42",
                Map.of("userId", 42L, "sessionId", 7L, "role", role),
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    private static void assertReconciled(JsonNode result) {
        assertThat(result.path("monthlyCosts")).hasSize(12);
        BigDecimal months = BigDecimal.ZERO;
        BigDecimal employees = BigDecimal.ZERO;
        BigDecimal departments = BigDecimal.ZERO;
        for (JsonNode value : result.path("monthlyCosts")) {
            assertThat(value.decimalValue()).isNotNegative();
            months = months.add(value.decimalValue());
        }
        for (JsonNode employee : result.path("employees")) employees = employees.add(employee.path("totalAnnualCost").decimalValue());
        for (JsonNode department : result.path("departments")) departments = departments.add(department.path("totalAnnualCost").decimalValue());
        assertThat(months).isEqualByComparingTo(result.path("totalAnnualCost").decimalValue());
        assertThat(employees).isEqualByComparingTo(result.path("totalAnnualCost").decimalValue());
        assertThat(departments).isEqualByComparingTo(result.path("totalAnnualCost").decimalValue());
    }

    private static Stream<Arguments> invalidBudgetFields() {
        return Stream.of(
                Arguments.of("budgetYear", 0),
                Arguments.of("budgetYear", -1),
                Arguments.of("budgetYear", 1000000000),
                Arguments.of("budgetYear", new BigDecimal("2027.9")),
                Arguments.of("budgetYear", null),
                Arguments.of("annualCostLimit", "0.00"),
                Arguments.of("annualCostLimit", "-0.01"),
                Arguments.of("annualCostLimit", "1.001"),
                Arguments.of("annualCostLimit", "1000000000000.00"),
                Arguments.of("annualCostLimit", null));
    }

    private static Stream<String> invalidContributions() {
        return Stream.of("-0.01", "100.01", "32.001", null);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClockConfiguration {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        }
    }
}
