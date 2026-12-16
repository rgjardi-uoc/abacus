package com.abacus.scenario.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.abacus.scenario.domain.BudgetSnapshot;
import com.abacus.scenario.domain.ScenarioError;
import com.abacus.scenario.domain.ScenarioException;
import com.abacus.scenario.domain.SnapshotEmployee;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.time.LocalDate;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class BudgetRestAdapterTest {

    private static final String ENDPOINT = "http://budget.internal/api/budgets/8/snapshot";

    private MockRestServiceServer budget;
    private BudgetRestAdapter adapter;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        budget = MockRestServiceServer.bindTo(builder).build();
        adapter = new BudgetRestAdapter(builder.build(), URI.create("http://budget.internal"));
    }

    @Test
    void readsFrozenInputsAndForwardsTheCallerToken() {
        budget.expect(requestTo(ENDPOINT)).andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer caller-token"))
                .andRespond(withSuccess(snapshotBody(employeeBody()).replace("\"lines\"",
                        "\"description\":\"Presupuesto inicial\",\"lines\""), MediaType.APPLICATION_JSON));
        budget.expect(requestTo(ENDPOINT)).andRespond(withSuccess(snapshotBody(employeeBody()), MediaType.APPLICATION_JSON));

        BudgetSnapshot snapshot = adapter.getSnapshot(8L, "caller-token");

        assertThat(snapshot.id()).isEqualTo(8L);
        assertThat(snapshot.budgetYear()).isEqualTo(2027);
        assertThat(snapshot.description()).isEqualTo("Presupuesto inicial");
        assertThat(snapshot.annualCostLimit()).isEqualByComparingTo("50000.00");
        assertThat(snapshot.appliedEmployerContributionPercentage()).isEqualByComparingTo("30.00");
        assertThat(snapshot.totalAnnualCost()).isEqualByComparingTo("20800.00");
        assertThat(snapshot.lines()).hasSize(1);
        SnapshotEmployee line = snapshot.lines().get(0);
        assertThat(line.sourceEmployeeId()).isEqualTo(9L);
        assertThat(line.employeeFullName()).isEqualTo("Marta García");
        assertThat(line.sourceDepartmentId()).isEqualTo(3L);
        assertThat(line.departmentName()).isEqualTo("Operaciones");
        assertThat(line.annualGrossSalary()).isEqualByComparingTo("30000.00");
        assertThat(line.annualSalarySupplements()).isEqualByComparingTo("2000.00");
        assertThat(line.workloadPercentage()).isEqualByComparingTo("50.00");
        assertThat(line.hireDate()).isEqualTo(LocalDate.of(2020, 1, 1));
        assertThat(line.terminationDate()).isEqualTo(LocalDate.of(2027, 12, 31));
        assertThat(adapter.getSnapshot(8L, "caller-token").description()).isNull();
        budget.verify();
    }

    @ParameterizedTest
    @MethodSource("remoteErrors")
    void mapsRemoteFailuresWithoutExposingTheUpstreamBody(HttpStatus status, ScenarioError expected) {
        budget.expect(requestTo(ENDPOINT)).andRespond(withStatus(status)
                .contentType(MediaType.APPLICATION_JSON).body("{\"message\":\"private-upstream-detail\"}"));

        assertThatThrownBy(() -> adapter.getSnapshot(8L, "caller-token"))
                .isInstanceOfSatisfying(ScenarioException.class, exception -> {
                    assertThat(exception.code()).isEqualTo(expected);
                    assertThat(exception.getMessage()).doesNotContain("private-upstream-detail");
                });
        budget.verify();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidSnapshots")
    void rejectsUnusableSnapshotResponses(String condition, String body) {
        budget.expect(requestTo(ENDPOINT)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertUnavailable();
        budget.verify();
    }

    @Test
    void networkTimeoutIsReportedAsAnUnavailableBudget() {
        budget.expect(requestTo(ENDPOINT)).andRespond(withException(new SocketTimeoutException("timed out")));

        assertUnavailable();
        budget.verify();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void requiresACallerTokenBeforeRequestingFrozenInputs(String token) {
        assertThatThrownBy(() -> adapter.getSnapshot(8L, token))
                .isInstanceOfSatisfying(ScenarioException.class,
                        exception -> assertThat(exception.code()).isEqualTo(ScenarioError.UNAUTHORIZED));
        budget.verify();
    }

    private void assertUnavailable() {
        assertThatThrownBy(() -> adapter.getSnapshot(8L, "caller-token"))
                .isInstanceOfSatisfying(ScenarioException.class,
                        exception -> assertThat(exception.code()).isEqualTo(ScenarioError.BUDGET_UNAVAILABLE));
    }

    private static Stream<Arguments> remoteErrors() {
        return Stream.of(
                Arguments.of(HttpStatus.UNAUTHORIZED, ScenarioError.UNAUTHORIZED),
                Arguments.of(HttpStatus.FORBIDDEN, ScenarioError.FORBIDDEN),
                Arguments.of(HttpStatus.NOT_FOUND, ScenarioError.BUDGET_NOT_FOUND),
                Arguments.of(HttpStatus.INTERNAL_SERVER_ERROR, ScenarioError.BUDGET_UNAVAILABLE),
                Arguments.of(HttpStatus.SERVICE_UNAVAILABLE, ScenarioError.BUDGET_UNAVAILABLE));
    }

    private static Stream<Arguments> invalidSnapshots() {
        String valid = snapshotBody(employeeBody());
        return Stream.of(
                Arguments.of("empty response", ""),
                Arguments.of("null response", "null"),
                Arguments.of("malformed JSON", "{"),
                Arguments.of("missing snapshot fields", "{}"),
                Arguments.of("unexpected snapshot identifier", valid.replace("\"id\":8", "\"id\":7")),
                Arguments.of("missing snapshot identifier", valid.replace("\"id\":8", "\"id\":null")),
                Arguments.of("invalid budget year", valid.replace("\"budgetYear\":2027", "\"budgetYear\":0")),
                Arguments.of("missing annual limit", valid.replace("\"annualCostLimit\":50000.00", "\"annualCostLimit\":null")),
                Arguments.of("invalid contribution", valid.replace("\"appliedEmployerContributionPercentage\":30.00", "\"appliedEmployerContributionPercentage\":101.00")),
                Arguments.of("missing original cost", valid.replace("\"totalAnnualCost\":20800.00", "\"totalAnnualCost\":null")),
                Arguments.of("null employees", valid.replace("\"lines\":[" + employeeBody() + "]", "\"lines\":null")),
                Arguments.of("empty employees", snapshotBody("")),
                Arguments.of("null employee", snapshotBody("null")),
                Arguments.of("duplicated employee", snapshotBody(employeeBody() + "," + employeeBody())),
                Arguments.of("missing employee identifier", valid.replace("\"sourceEmployeeId\":9", "\"sourceEmployeeId\":null")),
                Arguments.of("missing salary", valid.replace("\"annualGrossSalary\":30000.00", "\"annualGrossSalary\":null")),
                Arguments.of("invalid workload", valid.replace("\"workloadPercentage\":50.00", "\"workloadPercentage\":101.00")),
                Arguments.of("missing hire date", valid.replace("\"hireDate\":\"2020-01-01\"", "\"hireDate\":null")),
                Arguments.of("employee outside exercise", valid.replace("\"hireDate\":\"2020-01-01\"", "\"hireDate\":\"2028-01-01\"")
                        .replace("\"terminationDate\":\"2027-12-31\"", "\"terminationDate\":null")),
                Arguments.of("termination before hire", valid.replace("\"terminationDate\":\"2027-12-31\"", "\"terminationDate\":\"2019-12-31\"")));
    }

    private static String snapshotBody(String employees) {
        return """
                {"id":8,"budgetYear":2027,"annualCostLimit":50000.00,
                 "appliedEmployerContributionPercentage":30.00,"totalAnnualCost":20800.00,
                 "lines":[%s]}
                """.formatted(employees);
    }

    private static String employeeBody() {
        return """
                {"sourceEmployeeId":9,"employeeFullName":"Marta García","sourceDepartmentId":3,
                 "departmentName":"Operaciones","annualGrossSalary":30000.00,
                 "annualSalarySupplements":2000.00,"workloadPercentage":50.00,
                 "hireDate":"2020-01-01","terminationDate":"2027-12-31"}
                """;
    }
}
