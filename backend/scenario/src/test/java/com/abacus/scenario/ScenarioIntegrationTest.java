package com.abacus.scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.abacus.scenario.application.port.out.BudgetClient;
import com.abacus.scenario.application.port.out.WorkforceClient;
import com.abacus.scenario.domain.BudgetSnapshot;
import com.abacus.scenario.domain.ScenarioError;
import com.abacus.scenario.domain.ScenarioException;
import com.abacus.scenario.domain.SnapshotEmployee;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

@SpringBootTest(properties = "INTERNAL_AUTH_TOKEN=test-internal-secret")
@AutoConfigureMockMvc
@Testcontainers
class ScenarioIntegrationTest {
    private static final String SCENARIOS = "/api/scenarios";
    @Container
    static final PostgreSQLContainer<?> DATABASE = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("scenario").withUsername("abacus_scenario").withPassword("integration_password");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean OpaqueTokenIntrospector introspector;
    @MockitoBean BudgetClient budgets;
    @MockitoBean WorkforceClient workforce;

    @BeforeEach
    void resetScenarios() {
        jdbc.update("DELETE FROM scenario_adjustments");
        jdbc.update("DELETE FROM scenarios");
        when(introspector.introspect("rrhh-token")).thenReturn(principal("RRHH"));
        when(introspector.introspect("admin-token")).thenReturn(principal("ADMIN"));
        when(introspector.introspect("invalid-token")).thenThrow(new BadOpaqueTokenException("The session is inactive."));
        when(budgets.getSnapshot(anyLong(), anyString())).thenReturn(snapshot(null));
        when(workforce.getDepartmentName(anyLong(), anyString())).thenReturn("Departamento de prueba");
    }

    @Test
    void anonymousAndRevokedSessionsCannotReadOrWriteScenarios() throws Exception {
        mvc.perform(get(SCENARIOS)).andExpect(status().isUnauthorized());
        mvc.perform(post(SCENARIOS).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(createBody())))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(SCENARIOS).header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
        assertThat(count("scenarios")).isZero();
        verifyNoInteractions(budgets, workforce);
    }

    @ParameterizedTest
    @ValueSource(strings = {"RRHH", "ADMIN"})
    void bothRolesCanCreateListReadAndRenameAnEmptyScenario(String role) throws Exception {
        JsonNode created = read(call(post(SCENARIOS), role, createBody()).andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION)));
        long id = created.path("id").asLong();
        assertThat(created.path("createdByUserId").asLong()).isEqualTo(42L);
        assertThat(created.path("adjustments")).isEmpty();
        assertThat(created.path("baseBudget").path("lines").get(0).path("annualGrossSalary").decimalValue())
                .isEqualByComparingTo("30000.00");
        call(get(SCENARIOS), role, null).andExpect(status().isOk()).andExpect(jsonPath("$[0].adjustmentCount").value(0));
        call(get(SCENARIOS + "/" + id), role, null).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Escenario de prueba"));
        call(put(SCENARIOS + "/" + id), role, Map.of("name", "Nombre actualizado", "description", "Descripción nueva"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Nombre actualizado"));
        assertThat(jdbc.queryForObject("SELECT budget_id FROM scenarios WHERE id = ?", Long.class, id)).isEqualTo(1L);
        verifyNoInteractions(workforce);
    }

    @ParameterizedTest
    @ValueSource(strings = {"RRHH", "ADMIN"})
    void calculatesThePecSalaryExampleAndReturnsToTheBaseAfterRemovingTheAdjustment(String role) throws Exception {
        long id = create(role);
        JsonNode detail = read(call(post(path(id, "/adjustments")), role, salary("2027-01-01", "3"))
                .andExpect(status().isCreated()));
        long adjustmentId = detail.path("adjustments").get(0).path("id").asLong();
        call(post(path(id, "/calculate")), role, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAnnualCost").value(42770.00)).andExpect(jsonPath("$.difference").value(1170.00))
                .andExpect(jsonPath("$.monthlyCosts.length()").value(12)).andExpect(jsonPath("$.departments[0].departmentName").value("Tecnología"));
        call(delete(path(id, "/adjustments/" + adjustmentId)), role, null).andExpect(status().isNoContent());
        call(post(path(id, "/calculate")), role, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAnnualCost").value(41600.00)).andExpect(jsonPath("$.difference").value(0.00));
        assertThat(count("scenario_adjustments")).isZero();
        verifyNoInteractions(workforce);
    }

    @Test
    void allowsDifferentScenariosForTheSameBudgetEachWithItsOwnSingleSalaryIncrease() throws Exception {
        long first = create("RRHH");
        long second = create("RRHH");
        call(post(path(first, "/adjustments")), "RRHH", salary("2027-01-01", "3")).andExpect(status().isCreated());
        call(post(path(second, "/adjustments")), "RRHH", salary("2027-01-01", "5")).andExpect(status().isCreated());
        assertThat(count("scenario_adjustments")).isEqualTo(2);
    }

    @Test
    void rejectsAnotherSalaryIncreaseOnAnotherDateWithoutPersistingIt() throws Exception {
        long id = create("RRHH");
        call(post(path(id, "/adjustments")), "RRHH", salary("2027-01-01", "3")).andExpect(status().isCreated());
        call(post(path(id, "/adjustments")), "RRHH", salary("2027-07-01", "5"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SALARY_INCREASE_EXISTS"));
        assertThat(count("scenario_adjustments")).isEqualTo(1);
    }

    @Test
    void generalAndIndividualAdjustmentsCanShareADateButIndividualAdjustmentsCannot() throws Exception {
        long id = create("RRHH");
        call(post(path(id, "/adjustments")), "RRHH", salary("2027-07-01", "3")).andExpect(status().isCreated());
        call(post(path(id, "/adjustments")), "RRHH", workload("2027-07-01", "50")).andExpect(status().isCreated());
        call(post(path(id, "/adjustments")), "RRHH", termination("2027-07-01"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ADJUSTMENT_CONFLICT"));
        call(post(path(id, "/calculate")), "RRHH", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAnnualCost").value(31492.50));
        assertThat(count("scenario_adjustments")).isEqualTo(2);
    }

    @Test
    void validatesExistingAdjustmentsWhenAddingAnEarlierTermination() throws Exception {
        long id = create("RRHH");
        call(post(path(id, "/adjustments")), "RRHH", workload("2027-08-01", "50")).andExpect(status().isCreated());
        call(post(path(id, "/adjustments")), "RRHH", termination("2027-07-01"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMPLOYEE_NOT_ACTIVE"));
        assertThat(count("scenario_adjustments")).isEqualTo(1);
    }

    @Test
    void rejectsALaterWorkloadChangeAfterATermination() throws Exception {
        long id = create("RRHH");
        call(post(path(id, "/adjustments")), "RRHH", termination("2027-07-01")).andExpect(status().isCreated());
        call(post(path(id, "/adjustments")), "RRHH", workload("2027-08-01", "50"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMPLOYEE_NOT_ACTIVE"));
        assertThat(count("scenario_adjustments")).isEqualTo(1);
    }

    @Test
    void onlyTargetsEmployeesInTheFrozenBudget() throws Exception {
        long id = create("RRHH");
        Map<String, Object> input = workload("2027-07-01", "50");
        input.put("sourceEmployeeId", 999L);
        call(post(path(id, "/adjustments")), "RRHH", input).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMPLOYEE_NOT_IN_BUDGET"));
        verifyNoInteractions(workforce);
    }

    @Test
    void rejectsAnEmployeeAlreadyTerminatedInTheFrozenBudget() throws Exception {
        when(budgets.getSnapshot(anyLong(), anyString())).thenReturn(snapshot("2027-06-30"));
        long id = create("RRHH");
        call(post(path(id, "/adjustments")), "RRHH", workload("2027-07-01", "50"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMPLOYEE_NOT_ACTIVE"));
    }

    @Test
    void storesTheHireDepartmentNameAndCalculatesWithoutWorkforceAfterwards() throws Exception {
        long id = create("RRHH");
        JsonNode detail = read(call(post(path(id, "/adjustments")), "RRHH", hire())
                .andExpect(status().isCreated()).andExpect(jsonPath("$.adjustments[0].hireDepartmentName").value("Departamento de prueba")));
        clearInvocations(workforce);
        when(workforce.getDepartmentName(anyLong(), anyString()))
                .thenThrow(new ScenarioException(ScenarioError.WORKFORCE_UNAVAILABLE, "The workforce service is unavailable."));
        call(post(path(id, "/calculate")), "RRHH", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAnnualCost").value(57200.00))
                .andExpect(jsonPath("$.departments[1].departmentName").value("Departamento de prueba"));
        call(get(path(id, "")), "RRHH", null).andExpect(status().isOk());
        assertThat(detail.path("baseBudget").path("totalAnnualCost").decimalValue()).isEqualByComparingTo("41600.00");
        verifyNoInteractions(workforce);
    }

    @Test
    void aHireCanBeRemovedWithoutConsultingItsDepartmentAgain() throws Exception {
        long id = create("RRHH");
        JsonNode detail = read(call(post(path(id, "/adjustments")), "RRHH", hire()).andExpect(status().isCreated()));
        long adjustment = detail.path("adjustments").get(0).path("id").asLong();
        clearInvocations(workforce);
        call(delete(path(id, "/adjustments/" + adjustment)), "RRHH", null).andExpect(status().isNoContent());
        assertThat(count("scenario_adjustments")).isZero();
        verifyNoInteractions(workforce);
    }

    @Test
    void rejectsAMissingDepartmentWithoutStoringTheHire() throws Exception {
        long id = create("RRHH");
        when(workforce.getDepartmentName(anyLong(), anyString()))
                .thenThrow(new ScenarioException(ScenarioError.DEPARTMENT_NOT_FOUND, "Department was not found."));
        call(post(path(id, "/adjustments")), "RRHH", hire()).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DEPARTMENT_NOT_FOUND"));
        assertThat(count("scenario_adjustments")).isZero();
    }

    @ParameterizedTest
    @MethodSource("invalidAdjustments")
    void rejectsInvalidInputsBeforePersistingAnyAdjustment(Map<String, Object> input) throws Exception {
        long id = create("RRHH");
        call(post(path(id, "/adjustments")), "RRHH", input).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(count("scenario_adjustments")).isZero();
    }

    static Stream<Arguments> invalidAdjustments() {
        return Stream.of(
                salary("2026-12-31", "3"), salary("2028-01-01", "3"), salary("2027-01-01", "0"),
                salary("2027-01-01", "-1"), salary("2027-01-01", "10000"), salary("2027-01-01", "3.001"),
                workload("2027-01-01", "100.01"), workload("2027-01-01", "-1"),
                Map.of("adjustmentType", "UNKNOWN", "effectiveDate", "2027-01-01"),
                Map.of("adjustmentType", "SALARY_INCREASE", "effectiveDate", "2027-02-30", "salaryIncreasePercentage", "3"),
                Map.of("adjustmentType", "SALARY_INCREASE", "salaryIncreasePercentage", "3"),
                Map.of("adjustmentType", "SALARY_INCREASE", "effectiveDate", "2027-01-01", "salaryIncreasePercentage", "3", "sourceEmployeeId", 1),
                Map.of("adjustmentType", "TERMINATION", "effectiveDate", "2027-01-01", "sourceEmployeeId", 1, "newWorkloadPercentage", "50"),
                Map.of("adjustmentType", "HIRE", "effectiveDate", "2027-01-01", "hireDepartmentId", 20)
        ).map(Arguments::of);
    }

    @Test
    void rejectsClientSuppliedCreatorAndChangingTheBaseBudget() throws Exception {
        Map<String, Object> input = createBody();
        input.put("createdByUserId", 999L);
        call(post(SCENARIOS), "RRHH", input).andExpect(status().isBadRequest());
        assertThat(count("scenarios")).isZero();
        long id = create("RRHH");
        call(put(path(id, "")), "RRHH", Map.of("name", "Cambio", "budgetId", 2))
                .andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT budget_id FROM scenarios WHERE id = ?", Long.class, id)).isEqualTo(1L);
    }

    @Test
    void rejectsForgedDepartmentNamesAndFractionalIdentifiers() throws Exception {
        long id = create("RRHH");
        Map<String, Object> input = hire();
        input.put("hireDepartmentName", "Nombre inventado");
        call(post(path(id, "/adjustments")), "RRHH", input).andExpect(status().isBadRequest());
        call(post(SCENARIOS), "RRHH", Map.of("budgetId", new BigDecimal("1.5"), "name", "Decimal"))
                .andExpect(status().isBadRequest());
        assertThat(count("scenario_adjustments")).isZero();
    }

    @Test
    void missingBudgetsAndUnavailableBudgetsDoNotLeavePartialScenarios() throws Exception {
        doThrow(new ScenarioException(ScenarioError.BUDGET_NOT_FOUND, "Budget was not found."))
                .when(budgets).getSnapshot(anyLong(), anyString());
        call(post(SCENARIOS), "RRHH", createBody()).andExpect(status().isNotFound());
        doThrow(new ScenarioException(ScenarioError.BUDGET_UNAVAILABLE, "The budget service is unavailable."))
                .when(budgets).getSnapshot(anyLong(), anyString());
        call(post(SCENARIOS), "RRHH", createBody()).andExpect(status().isServiceUnavailable());
        assertThat(count("scenarios")).isZero();
    }

    @Test
    void budgetOutageKeepsTheListAvailableAndRejectsCalculationAndWritesWithoutPartialChanges() throws Exception {
        long id = create("RRHH");
        JsonNode detail = read(call(post(path(id, "/adjustments")), "RRHH", salary("2027-01-01", "3"))
                .andExpect(status().isCreated()));
        long adjustment = detail.path("adjustments").get(0).path("id").asLong();
        when(budgets.getSnapshot(anyLong(), anyString()))
                .thenThrow(new ScenarioException(ScenarioError.BUDGET_UNAVAILABLE, "The budget service is unavailable."));
        call(get(SCENARIOS), "RRHH", null).andExpect(status().isOk()).andExpect(jsonPath("$[0].adjustmentCount").value(1));
        call(post(path(id, "/calculate")), "RRHH", null).andExpect(status().isServiceUnavailable());
        call(delete(path(id, "/adjustments/" + adjustment)), "RRHH", null).andExpect(status().isServiceUnavailable());
        call(put(path(id, "")), "RRHH", Map.of("name", "Sin guardar")).andExpect(status().isServiceUnavailable());
        assertThat(count("scenario_adjustments")).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT name FROM scenarios WHERE id = ?", String.class, id)).isEqualTo("Escenario de prueba");
    }

    @Test
    void anAdjustmentCannotBeRemovedThroughAnotherScenario() throws Exception {
        long first = create("RRHH");
        long second = create("RRHH");
        JsonNode detail = read(call(post(path(first, "/adjustments")), "RRHH", salary("2027-01-01", "3"))
                .andExpect(status().isCreated()));
        long adjustment = detail.path("adjustments").get(0).path("id").asLong();
        call(delete(path(second, "/adjustments/" + adjustment)), "RRHH", null).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ADJUSTMENT_NOT_FOUND"));
        assertThat(count("scenario_adjustments")).isEqualTo(1);
    }

    @Test
    void missingRecordsAndUnsupportedHttpRequestsKeepTheirProperStatus() throws Exception {
        call(get(SCENARIOS + "/99999"), "RRHH", null).andExpect(status().isNotFound());
        call(get(SCENARIOS + "/0"), "RRHH", null).andExpect(status().isBadRequest());
        call(delete(SCENARIOS), "RRHH", null).andExpect(status().isMethodNotAllowed());
        mvc.perform(post(SCENARIOS).header(HttpHeaders.AUTHORIZATION, "Bearer rrhh-token")
                        .contentType(MediaType.TEXT_PLAIN).content("text"))
                .andExpect(status().isUnsupportedMediaType());
        mvc.perform(get(SCENARIOS).header(HttpHeaders.AUTHORIZATION, "Bearer rrhh-token").accept(MediaType.TEXT_PLAIN))
                .andExpect(status().isNotAcceptable());
        call(get(SCENARIOS + "/missing/endpoint"), "RRHH", null).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"RRHH", "ADMIN"})
    void comparesBudgetsFromTheSameYearWithTheirOwnFrozenConditionsWithoutWriting(String role) throws Exception {
        when(budgets.getSnapshot(eq(2L), anyString())).thenReturn(alternativeSnapshot(2027));
        long first = create(role);
        long second = create(role, 2L);
        call(post(path(first, "/adjustments")), role, salary("2027-01-01", "3")).andExpect(status().isCreated());
        call(post(path(second, "/adjustments")), role, salary("2027-01-01", "10")).andExpect(status().isCreated());
        List<Map<String, Object>> savedScenarios = jdbc.queryForList("SELECT * FROM scenarios ORDER BY id");
        List<Map<String, Object>> savedAdjustments = jdbc.queryForList("SELECT * FROM scenario_adjustments ORDER BY id");

        call(post(SCENARIOS + "/compare"), role, Map.of("budgetId", 1L, "scenarioIds", List.of(second, first)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reference.id").value(1))
                .andExpect(jsonPath("$.reference.budgetYear").value(2027))
                .andExpect(jsonPath("$.reference.totalAnnualCost").value(41600.00))
                .andExpect(jsonPath("$.reference.margin").value(73400.00))
                .andExpect(jsonPath("$.alternatives.length()").value(2))
                .andExpect(jsonPath("$.alternatives[0].id").value(second))
                .andExpect(jsonPath("$.alternatives[0].budgetId").value(2))
                .andExpect(jsonPath("$.alternatives[0].budget.description").value("Alternativa congelada"))
                .andExpect(jsonPath("$.alternatives[0].budget.appliedEmployerContributionPercentage").value(40.00))
                .andExpect(jsonPath("$.alternatives[0].budget.annualCostLimit").value(30000.00))
                .andExpect(jsonPath("$.alternatives[0].totalAnnualCost").value(31500.00))
                .andExpect(jsonPath("$.alternatives[0].difference").value(-10100.00))
                .andExpect(jsonPath("$.alternatives[0].margin").value(-1500.00))
                .andExpect(jsonPath("$.alternatives[0].error").doesNotExist())
                .andExpect(jsonPath("$.alternatives[1].id").value(first))
                .andExpect(jsonPath("$.alternatives[1].budget.appliedEmployerContributionPercentage").value(30.00))
                .andExpect(jsonPath("$.alternatives[1].totalAnnualCost").value(42770.00))
                .andExpect(jsonPath("$.alternatives[1].difference").value(1170.00))
                .andExpect(jsonPath("$.alternatives[1].margin").value(72230.00));

        assertThat(jdbc.queryForList("SELECT * FROM scenarios ORDER BY id")).isEqualTo(savedScenarios);
        assertThat(jdbc.queryForList("SELECT * FROM scenario_adjustments ORDER BY id")).isEqualTo(savedAdjustments);
        verifyNoInteractions(workforce);
    }

    @Test
    void showsOnlyTheReferenceWhenTheScenarioSelectionIsMissingNullOrEmpty() throws Exception {
        Map<String, Object> nullSelection = new LinkedHashMap<>(Map.of("budgetId", 1L));
        nullSelection.put("scenarioIds", null);
        List<Map<String, Object>> selections = List.of(Map.of("budgetId", 1L), nullSelection,
                Map.of("budgetId", 1L, "scenarioIds", List.of()));
        for (Map<String, Object> input : selections) {
            call(post(SCENARIOS + "/compare"), "RRHH", input).andExpect(status().isOk())
                    .andExpect(jsonPath("$.reference.id").value(1))
                    .andExpect(jsonPath("$.reference.totalAnnualCost").value(41600.00))
                    .andExpect(jsonPath("$.alternatives.length()").value(0));
        }
        assertThat(count("scenarios")).isZero();
        verifyNoInteractions(workforce);
    }

    @Test
    void rejectsComparingAnAlternativeFromAnotherYear() throws Exception {
        when(budgets.getSnapshot(eq(2L), anyString())).thenReturn(alternativeSnapshot(2028));
        long id = create("RRHH", 2L);

        call(post(SCENARIOS + "/compare"), "RRHH", Map.of("budgetId", 1L, "scenarioIds", List.of(id)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.scenarioIds").exists());

        assertThat(count("scenarios")).isEqualTo(1);
        assertThat(count("scenario_adjustments")).isZero();
        verifyNoInteractions(workforce);
    }

    @Test
    void distinguishesInvalidAndMissingAlternativesWithoutHidingValidResults() throws Exception {
        long invalid = create("RRHH");
        long valid = create("RRHH");
        call(post(path(invalid, "/adjustments")), "RRHH", workload("2027-07-01", "50"))
                .andExpect(status().isCreated());
        jdbc.update("UPDATE scenario_adjustments SET source_employee_id = ? WHERE scenario_id = ?", 99999L, invalid);

        JsonNode response = read(call(post(SCENARIOS + "/compare"), "RRHH",
                Map.of("budgetId", 1L, "scenarioIds", List.of(invalid, 99999L, valid)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alternatives.length()").value(3))
                .andExpect(jsonPath("$.alternatives[0].error.code").value("EMPLOYEE_NOT_IN_BUDGET"))
                .andExpect(jsonPath("$.alternatives[1].error.code").value("SCENARIO_NOT_FOUND"))
                .andExpect(jsonPath("$.alternatives[2].id").value(valid))
                .andExpect(jsonPath("$.alternatives[2].totalAnnualCost").value(41600.00))
                .andExpect(jsonPath("$.alternatives[2].difference").value(0.00))
                .andExpect(jsonPath("$.alternatives[2].error").doesNotExist()));

        assertThat(response.path("alternatives").get(0).path("totalAnnualCost").isNull()).isTrue();
        assertThat(count("scenarios")).isEqualTo(2);
        assertThat(count("scenario_adjustments")).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT source_employee_id FROM scenario_adjustments WHERE scenario_id = ?",
                Long.class, invalid)).isEqualTo(99999L);
        verifyNoInteractions(workforce);
    }

    @Test
    void anUnavailableAlternativeBudgetDoesNotHideResultsFromAnAvailableBudget() throws Exception {
        when(budgets.getSnapshot(eq(2L), anyString())).thenReturn(alternativeSnapshot(2027));
        long unavailable = create("RRHH", 2L);
        long available = create("RRHH");
        when(budgets.getSnapshot(eq(2L), anyString()))
                .thenThrow(new ScenarioException(ScenarioError.BUDGET_UNAVAILABLE, "The budget service is unavailable."));

        call(post(SCENARIOS + "/compare"), "RRHH",
                Map.of("budgetId", 1L, "scenarioIds", List.of(unavailable, available)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alternatives[0].id").value(unavailable))
                .andExpect(jsonPath("$.alternatives[0].error.code").value("BUDGET_UNAVAILABLE"))
                .andExpect(jsonPath("$.alternatives[1].id").value(available))
                .andExpect(jsonPath("$.alternatives[1].totalAnnualCost").value(41600.00));
        verifyNoInteractions(workforce);
    }

    @ParameterizedTest
    @ValueSource(strings = {"UNAUTHORIZED", "FORBIDDEN"})
    void anUpstreamAuthorizationFailureRejectsTheWholeComparison(String code) throws Exception {
        when(budgets.getSnapshot(eq(2L), anyString())).thenReturn(alternativeSnapshot(2027));
        long id = create("RRHH", 2L);
        when(budgets.getSnapshot(eq(2L), anyString()))
                .thenThrow(new ScenarioException(ScenarioError.valueOf(code), "Access is denied."));

        ResultActions response = call(post(SCENARIOS + "/compare"), "RRHH",
                Map.of("budgetId", 1L, "scenarioIds", List.of(id)))
                .andExpect(status().is(code.equals("UNAUTHORIZED") ? 401 : 403))
                .andExpect(jsonPath("$.code").value(code));
        if (code.equals("UNAUTHORIZED")) response.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
        verifyNoInteractions(workforce);
    }

    @Test
    void anonymousAndRevokedSessionsCannotCompareBudgets() throws Exception {
        byte[] body = json.writeValueAsBytes(Map.of("budgetId", 1L, "scenarioIds", List.of()));
        mvc.perform(post(SCENARIOS + "/compare").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(SCENARIOS + "/compare").header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(budgets, workforce);
    }

    @Test
    void rejectsInvalidComparisonIdentifiersAndMalformedRequests() throws Exception {
        List<Map<String, Object>> invalidInputs = List.of(
                Map.of("budgetId", 0, "scenarioIds", List.of()),
                Map.of("budgetId", 1, "scenarioIds", List.of(-1)),
                Map.of("budgetId", 1, "scenarioIds", List.of(new BigDecimal("1.5"))),
                Map.of("budgetId", 1, "scenarioIds", List.of(), "createdByUserId", 999));
        for (Map<String, Object> input : invalidInputs) {
            call(post(SCENARIOS + "/compare"), "RRHH", input).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
        mvc.perform(post(SCENARIOS + "/compare").header(HttpHeaders.AUTHORIZATION, "Bearer rrhh-token")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"budgetId\":1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(count("scenarios")).isZero();
        assertThat(count("scenario_adjustments")).isZero();
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String role, Object body) throws Exception {
        request.header(HttpHeaders.AUTHORIZATION, "Bearer " + role.toLowerCase(java.util.Locale.ROOT) + "-token");
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body));
        return mvc.perform(request);
    }

    private JsonNode read(ResultActions actions) throws Exception {
        return json.readTree(actions.andReturn().getResponse().getContentAsByteArray());
    }

    private long create(String role) throws Exception {
        return read(call(post(SCENARIOS), role, createBody()).andExpect(status().isCreated())).path("id").asLong();
    }

    private long create(String role, Long budgetId) throws Exception {
        Map<String, Object> input = createBody();
        input.put("budgetId", budgetId);
        return read(call(post(SCENARIOS), role, input).andExpect(status().isCreated())).path("id").asLong();
    }

    private int count(String table) { return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class); }
    private static String path(long id, String suffix) { return SCENARIOS + "/" + id + suffix; }
    private static Map<String, Object> createBody() { return new LinkedHashMap<>(Map.of("budgetId", 1, "name", "Escenario de prueba")); }
    private static Map<String, Object> salary(String date, String percentage) {
        return new LinkedHashMap<>(Map.of("adjustmentType", "SALARY_INCREASE", "effectiveDate", date, "salaryIncreasePercentage", percentage));
    }
    private static Map<String, Object> workload(String date, String percentage) {
        return new LinkedHashMap<>(Map.of("adjustmentType", "WORKLOAD_CHANGE", "effectiveDate", date, "sourceEmployeeId", 1, "newWorkloadPercentage", percentage));
    }
    private static Map<String, Object> termination(String date) {
        return new LinkedHashMap<>(Map.of("adjustmentType", "TERMINATION", "effectiveDate", date, "sourceEmployeeId", 1));
    }
    private static Map<String, Object> hire() {
        return new LinkedHashMap<>(Map.of("adjustmentType", "HIRE", "effectiveDate", "2027-07-01", "hireFullName", "Ana Ruiz",
                "hireJobTitle", "Analista", "hireDepartmentId", 20, "hireAnnualGrossSalary", "24000", "hireAnnualSalarySupplements", "0", "hireWorkloadPercentage", "100"));
    }
    private static BudgetSnapshot snapshot(String terminationDate) {
        return new BudgetSnapshot(1L, 2027, new BigDecimal("115000.00"), new BigDecimal("30.00"), new BigDecimal("41600.00"),
                List.of(new SnapshotEmployee(1L, "Marta García", 10L, "Tecnología", new BigDecimal("30000.00"),
                        new BigDecimal("2000.00"), new BigDecimal("100.00"), LocalDate.parse("2020-01-01"),
                        terminationDate == null ? null : LocalDate.parse(terminationDate))), null);
    }

    private static BudgetSnapshot alternativeSnapshot(int budgetYear) {
        return new BudgetSnapshot(2L, budgetYear, new BigDecimal("30000.00"), new BigDecimal("40.00"),
                new BigDecimal("28700.00"), List.of(new SnapshotEmployee(2L, "Ana Ruiz", 20L, "Operaciones",
                        new BigDecimal("40000.00"), new BigDecimal("1000.00"), new BigDecimal("50.00"),
                        LocalDate.of(2020, 1, 1), null)), "Alternativa congelada");
    }
    private static OAuth2AuthenticatedPrincipal principal(String role) {
        return new DefaultOAuth2AuthenticatedPrincipal("42", Map.of("sub", "42", "userId", 42L, "role", role),
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }
}
