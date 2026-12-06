package com.abacus.budget.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.abacus.budget.domain.BudgetError;
import com.abacus.budget.domain.BudgetException;
import com.abacus.budget.domain.BudgetLine;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class WorkforceRestAdapterTest {

    private static final String ENDPOINT = "http://workforce.internal/api/workforce/employees";

    private MockRestServiceServer workforce;
    private WorkforceRestAdapter adapter;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        workforce = MockRestServiceServer.bindTo(builder).build();
        adapter = new WorkforceRestAdapter(builder.build(), URI.create("http://workforce.internal"));
    }

    @Test
    void obtainsAllEmployeesAndRelaysTheCallerTokenWithoutFilteringByCurrentStatus() {
        workforce.expect(requestTo(ENDPOINT)).andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer caller-token"))
                .andRespond(withSuccess("""
                        [{"id":9,"firstName":"Marta","lastName":"García","departmentId":3,
                          "departmentName":"Operaciones","jobTitle":"Analista",
                          "annualGrossSalary":30000.00,"annualSalarySupplements":2000.00,
                          "workloadPercentage":50.00,"hireDate":"2020-01-01",
                          "terminationDate":"2027-12-31","status":"TERMINATED"}]
                        """, MediaType.APPLICATION_JSON));

        List<BudgetLine> lines = adapter.getEmployees("caller-token");

        assertThat(lines).hasSize(1);
        BudgetLine line = lines.get(0);
        assertThat(line.sourceEmployeeId()).isEqualTo(9L);
        assertThat(line.employeeFullName()).isEqualTo("Marta García");
        assertThat(line.sourceDepartmentId()).isEqualTo(3L);
        assertThat(line.departmentName()).isEqualTo("Operaciones");
        assertThat(line.annualGrossSalary()).isEqualByComparingTo("30000.00");
        assertThat(line.annualSalarySupplements()).isEqualByComparingTo("2000.00");
        assertThat(line.workloadPercentage()).isEqualByComparingTo("50.00");
        assertThat(line.hireDate()).isEqualTo(LocalDate.of(2020, 1, 1));
        assertThat(line.terminationDate()).isEqualTo(LocalDate.of(2027, 12, 31));
        workforce.verify();
    }

    @Test
    void emptyWorkforceIsAValidSourceForAPreview() {
        workforce.expect(requestTo(ENDPOINT)).andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThat(adapter.getEmployees("caller-token")).isEmpty();
        workforce.verify();
    }

    @ParameterizedTest
    @MethodSource("remoteErrors")
    void mapsRemoteFailuresWithoutExposingTheRemoteBody(HttpStatus status, BudgetError expected) {
        workforce.expect(requestTo(ENDPOINT)).andRespond(withStatus(status)
                .contentType(MediaType.APPLICATION_JSON).body("{\"message\":\"private-upstream-detail\"}"));

        assertThatThrownBy(() -> adapter.getEmployees("caller-token"))
                .isInstanceOfSatisfying(BudgetException.class, exception -> {
                    assertThat(exception.code()).isEqualTo(expected);
                    assertThat(exception.getMessage()).doesNotContain("private-upstream-detail");
                });
        workforce.verify();
    }

    @Test
    void timeoutIsReportedAsAnUnavailableWorkforce() {
        workforce.expect(requestTo(ENDPOINT)).andRespond(withException(new SocketTimeoutException("timed out")));

        assertUnavailable();
        workforce.verify();
    }

    @Test
    void malformedJsonIsReportedAsAnUnavailableWorkforce() {
        workforce.expect(requestTo(ENDPOINT)).andRespond(withSuccess("[{", MediaType.APPLICATION_JSON));

        assertUnavailable();
        workforce.verify();
    }

    private void assertUnavailable() {
        assertThatThrownBy(() -> adapter.getEmployees("caller-token"))
                .isInstanceOfSatisfying(BudgetException.class,
                        exception -> assertThat(exception.code()).isEqualTo(BudgetError.WORKFORCE_UNAVAILABLE));
    }

    private static Stream<Arguments> remoteErrors() {
        return Stream.of(
                Arguments.of(HttpStatus.SERVICE_UNAVAILABLE, BudgetError.WORKFORCE_UNAVAILABLE),
                Arguments.of(HttpStatus.INTERNAL_SERVER_ERROR, BudgetError.WORKFORCE_UNAVAILABLE),
                Arguments.of(HttpStatus.UNAUTHORIZED, BudgetError.UNAUTHORIZED),
                Arguments.of(HttpStatus.FORBIDDEN, BudgetError.FORBIDDEN));
    }
}
