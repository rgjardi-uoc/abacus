package com.abacus.scenario.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.abacus.scenario.domain.ScenarioError;
import com.abacus.scenario.domain.ScenarioException;
import java.net.SocketTimeoutException;
import java.net.URI;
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

class WorkforceRestAdapterTest {

    private static final String ENDPOINT = "http://workforce.internal/api/workforce/departments/3";

    private MockRestServiceServer workforce;
    private WorkforceRestAdapter adapter;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        workforce = MockRestServiceServer.bindTo(builder).build();
        adapter = new WorkforceRestAdapter(builder.build(), URI.create("http://workforce.internal"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void obtainsTheDepartmentNameIncludingInactiveDepartmentsAndRelaysTheCallerToken(boolean active) {
        workforce.expect(requestTo(ENDPOINT)).andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer caller-token"))
                .andRespond(withSuccess("""
                        {"id":3,"code":"TEC","name":"Tecnología","active":%s,"employeeCount":0}
                        """.formatted(active), MediaType.APPLICATION_JSON));

        assertThat(adapter.getDepartmentName(3L, "caller-token")).isEqualTo("Tecnología");
        workforce.verify();
    }

    @ParameterizedTest
    @MethodSource("remoteErrors")
    void mapsRemoteFailuresWithoutExposingTheRemoteBody(HttpStatus status, ScenarioError expected) {
        workforce.expect(requestTo(ENDPOINT)).andRespond(withStatus(status)
                .contentType(MediaType.APPLICATION_JSON).body("{\"message\":\"private-upstream-detail\"}"));

        assertThatThrownBy(() -> adapter.getDepartmentName(3L, "caller-token"))
                .isInstanceOfSatisfying(ScenarioException.class, exception -> {
                    assertThat(exception.code()).isEqualTo(expected);
                    assertThat(exception.getMessage()).doesNotContain("private-upstream-detail");
                });
        workforce.verify();
    }

    @ParameterizedTest
    @MethodSource("invalidDepartments")
    void rejectsUnusableDepartmentResponses(String body) {
        workforce.expect(requestTo(ENDPOINT)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertUnavailable();
        workforce.verify();
    }

    @Test
    void networkTimeoutIsReportedAsAnUnavailableWorkforce() {
        workforce.expect(requestTo(ENDPOINT)).andRespond(withException(new SocketTimeoutException("timed out")));

        assertUnavailable();
        workforce.verify();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void requiresACallerTokenBeforeRequestingDepartmentData(String token) {
        assertThatThrownBy(() -> adapter.getDepartmentName(3L, token))
                .isInstanceOfSatisfying(ScenarioException.class,
                        exception -> assertThat(exception.code()).isEqualTo(ScenarioError.UNAUTHORIZED));
        workforce.verify();
    }

    private void assertUnavailable() {
        assertThatThrownBy(() -> adapter.getDepartmentName(3L, "caller-token"))
                .isInstanceOfSatisfying(ScenarioException.class,
                        exception -> assertThat(exception.code()).isEqualTo(ScenarioError.WORKFORCE_UNAVAILABLE));
    }

    private static Stream<Arguments> remoteErrors() {
        return Stream.of(
                Arguments.of(HttpStatus.UNAUTHORIZED, ScenarioError.UNAUTHORIZED),
                Arguments.of(HttpStatus.FORBIDDEN, ScenarioError.FORBIDDEN),
                Arguments.of(HttpStatus.NOT_FOUND, ScenarioError.DEPARTMENT_NOT_FOUND),
                Arguments.of(HttpStatus.INTERNAL_SERVER_ERROR, ScenarioError.WORKFORCE_UNAVAILABLE),
                Arguments.of(HttpStatus.SERVICE_UNAVAILABLE, ScenarioError.WORKFORCE_UNAVAILABLE));
    }

    private static Stream<String> invalidDepartments() {
        return Stream.of("", "null", "{", "{}", "[]",
                "{\"id\":4,\"name\":\"Otro departamento\"}",
                "{\"id\":null,\"name\":\"Tecnología\"}",
                "{\"id\":3,\"name\":null}",
                "{\"id\":3,\"name\":\"   \"}",
                "{\"id\":3,\"name\":\"" + "A".repeat(121) + "\"}");
    }
}
