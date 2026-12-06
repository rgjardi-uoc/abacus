package com.abacus.workforce;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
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
@Import(WorkforceIntegrationTest.FixedClockConfiguration.class)
class WorkforceIntegrationTest {

    private static final String DEPARTMENTS = "/api/workforce/departments";
    private static final String EMPLOYEES = "/api/workforce/employees";
    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-01T23:30:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

    @Container
    static final PostgreSQLContainer<?> DATABASE = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("workforce").withUsername("abacus_workforce").withPassword("integration_password");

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

    private long operations;
    private long technology;

    @BeforeEach
    void resetWorkforce() {
        jdbc.update("DELETE FROM employees");
        jdbc.update("DELETE FROM departments");
        operations = jdbc.queryForObject("INSERT INTO departments (code, name) VALUES (?, ?) RETURNING id",
                Long.class, "OPS", "Operaciones");
        technology = jdbc.queryForObject("INSERT INTO departments (code, name) VALUES (?, ?) RETURNING id",
                Long.class, "TEC", "Tecnología");
        when(introspector.introspect("rrhh-token")).thenReturn(principal("RRHH"));
        when(introspector.introspect("admin-token")).thenReturn(principal("ADMIN"));
        when(introspector.introspect("invalid-token"))
                .thenThrow(new BadOpaqueTokenException("The access token is invalid or inactive."));
    }

    @Test
    void anonymousAndInvalidBearerRequestsCannotReadOrModifyWorkforce() throws Exception {
        mvc.perform(get(DEPARTMENTS)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc.perform(post(EMPLOYEES).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(employeeBody(operations))))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(EMPLOYEES).header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM employees", Integer.class)).isZero();
    }

    @Test
    void invalidHttpRequestsKeepTheirClientErrorStatusesAndSupportedMethods() throws Exception {
        request(get("/api/workforce/missing-endpoint"), "RRHH")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        request(put(EMPLOYEES), "RRHH")
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string(HttpHeaders.ALLOW, containsString("GET")))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
        request(post(EMPLOYEES).contentType(MediaType.TEXT_PLAIN).content("invalid"), "RRHH")
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(header().string(HttpHeaders.ACCEPT, containsString(MediaType.APPLICATION_JSON_VALUE)))
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        request(get(EMPLOYEES).accept(MediaType.TEXT_PLAIN), "RRHH")
                .andExpect(status().isNotAcceptable());
    }

    @ParameterizedTest
    @ValueSource(strings = {"RRHH", "ADMIN"})
    void bothRolesCanCreateReadAndEditDepartments(String role) throws Exception {
        JsonNode created = read(postJson(DEPARTMENTS, Map.of("code", "FIN", "name", "Finanzas"), role)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.activeEmployeeCount").value(0)));
        long id = created.path("id").longValue();
        assertThat(created.path("id").isIntegralNumber()).isTrue();
        assertThat(id).isPositive();
        assertThat(id).isNotEqualTo(operations).isNotEqualTo(technology);

        request(get(DEPARTMENTS + "/{id}", id), role)
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Finanzas"));
        putJson(DEPARTMENTS + "/" + id,
                Map.of("code", "FIN2", "name", "Finanzas corporativas", "active", false), role)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("FIN2"))
                .andExpect(jsonPath("$.active").value(false));
        assertThat(jdbc.queryForObject("SELECT is_active FROM departments WHERE id = ?", Boolean.class, id)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"RRHH", "ADMIN"})
    void bothRolesCanMaintainEmployeesAndPreserveTheirHistory(String role) throws Exception {
        Map<String, Object> body = employeeBody(operations);
        body.put("annualGrossSalary", new BigDecimal("34567.89"));
        body.put("annualSalarySupplements", new BigDecimal("1234.56"));
        body.put("workloadPercentage", new BigDecimal("80.25"));
        JsonNode created = read(postJson(EMPLOYEES, body, role).andExpect(status().isCreated()));
        long id = created.path("id").longValue();
        assertThat(id).isPositive();
        assertThat(created.path("departmentName").textValue()).isEqualTo("Operaciones");
        assertThat(created.path("status").textValue()).isEqualTo("ACTIVE");
        assertThat(created.path("annualGrossSalary").decimalValue()).isEqualByComparingTo("34567.89");
        assertThat(created.path("annualSalarySupplements").decimalValue()).isEqualByComparingTo("1234.56");
        assertThat(created.path("workloadPercentage").decimalValue()).isEqualByComparingTo("80.25");

        request(get(EMPLOYEES + "/{id}", id), role).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
        body.put("lastName", "García Pérez");
        body.put("departmentId", technology);
        body.put("terminationDate", TODAY.minusDays(1).toString());
        putJson(EMPLOYEES + "/" + id, body, role)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.departmentName").value("Tecnología"))
                .andExpect(jsonPath("$.status").value("TERMINATED"));

        request(get(EMPLOYEES + "/{id}", id), role).andExpect(status().isOk())
                .andExpect(jsonPath("$.terminationDate").value(TODAY.minusDays(1).toString()));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM employees WHERE id = ?", Integer.class, id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT department_id FROM employees WHERE id = ?", Long.class, id))
                .isEqualTo(technology);
    }

    @Test
    void employeeIdsAreGeneratedAndIdenticalNamesDoNotImplyDuplicatePeople() throws Exception {
        JsonNode first = createEmployee(employeeBody(operations));
        JsonNode second = createEmployee(employeeBody(operations));
        assertThat(first.path("id").isIntegralNumber()).isTrue();
        assertThat(second.path("id").longValue()).isPositive().isNotEqualTo(first.path("id").longValue());
        assertThat(first.has("employeeCode")).isFalse();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM employees", Integer.class)).isEqualTo(2);

        Map<String, Object> body = employeeBody(operations);
        body.put("id", 999999L);
        postJson(EMPLOYEES, body, "RRHH").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        body.remove("id");
        body.put("employeeCode", "EMP-001");
        postJson(EMPLOYEES, body, "RRHH").andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM employees", Integer.class)).isEqualTo(2);
    }

    @Test
    void searchAndFiltersCombineWithoutLosingHistoricalEmployees() throws Exception {
        long marta = createEmployee(employeeBody(operations)).path("id").longValue();
        Map<String, Object> ana = employeeBody(technology);
        ana.put("firstName", "Ana");
        ana.put("lastName", "Ruiz");
        ana.put("jobTitle", "Analista de sistemas!");
        long activeAna = createEmployee(ana).path("id").longValue();
        ana.put("firstName", "Laura");
        ana.put("terminationDate", TODAY.minusDays(1).toString());
        long historical = createEmployee(ana).path("id").longValue();

        assertThat(ids(read(request(get(EMPLOYEES).param("search", "mArTa gArCíA"), "RRHH")
                .andExpect(status().isOk())))).containsExactly(marta);
        assertThat(ids(read(request(get(EMPLOYEES).param("search", "aNaLiStA"), "RRHH")
                .andExpect(status().isOk())))).containsExactlyInAnyOrder(activeAna, historical);
        assertThat(ids(read(request(get(EMPLOYEES).param("departmentId", Long.toString(technology))
                        .param("status", "ACTIVE").param("search", "SISTEMAS"), "RRHH")
                .andExpect(status().isOk())))).containsExactly(activeAna);
        assertThat(ids(read(request(get(EMPLOYEES).param("search", "%"), "RRHH")
                .andExpect(status().isOk())))).containsExactlyInAnyOrder(marta, activeAna, historical);
        assertThat(ids(read(request(get(EMPLOYEES).param("search", "r_iz"), "RRHH")
                .andExpect(status().isOk())))).containsExactlyInAnyOrder(activeAna, historical);
        assertThat(ids(read(request(get(EMPLOYEES).param("search", "!"), "RRHH")
                .andExpect(status().isOk())))).containsExactlyInAnyOrder(activeAna, historical);
        assertThat(ids(read(request(get(EMPLOYEES).param("search", "' OR 1=1 --"), "RRHH")
                .andExpect(status().isOk())))).isEmpty();
        assertThat(ids(read(request(get(EMPLOYEES), "RRHH").andExpect(status().isOk()))))
                .containsExactlyInAnyOrder(marta, activeAna, historical);
        assertThat(ids(read(request(get(EMPLOYEES).param("status", "TERMINATED"), "RRHH")
                .andExpect(status().isOk())))).containsExactly(historical);
    }

    @Test
    void madridDateAndInclusiveTerminationDetermineStatusesAndDepartmentCounts() throws Exception {
        Map<String, Object> body = employeeBody(operations);
        body.put("hireDate", TODAY.toString());
        long startingToday = createEmployee(body).path("id").longValue();
        body.put("hireDate", TODAY.minusYears(1).toString());
        body.put("terminationDate", TODAY.toString());
        long finishingToday = createEmployee(body).path("id").longValue();
        body.put("hireDate", TODAY.plusDays(1).toString());
        body.put("terminationDate", null);
        long future = createEmployee(body).path("id").longValue();
        body.put("hireDate", TODAY.minusYears(1).toString());
        body.put("terminationDate", TODAY.minusDays(1).toString());
        long historical = createEmployee(body).path("id").longValue();

        assertThat(ids(read(request(get(EMPLOYEES).param("status", "ACTIVE"), "RRHH")
                .andExpect(status().isOk())))).containsExactlyInAnyOrder(startingToday, finishingToday);
        assertThat(ids(read(request(get(EMPLOYEES).param("status", "UPCOMING"), "RRHH")
                .andExpect(status().isOk())))).containsExactly(future);
        assertThat(ids(read(request(get(EMPLOYEES).param("status", "TERMINATED"), "RRHH")
                .andExpect(status().isOk())))).containsExactly(historical);
        request(get(DEPARTMENTS + "/{id}", operations), "RRHH").andExpect(status().isOk())
                .andExpect(jsonPath("$.activeEmployeeCount").value(2));
    }

    @Test
    void departmentsWithEmployeesActiveTodayCannotBeDeactivated() throws Exception {
        Map<String, Object> body = employeeBody(operations);
        body.put("terminationDate", TODAY.toString());
        createEmployee(body);

        updateDepartment(operations, "OPS", "Operaciones", false)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DEPARTMENT_HAS_ACTIVE_EMPLOYEES"));
        assertThat(jdbc.queryForObject("SELECT is_active FROM departments WHERE id = ?", Boolean.class, operations))
                .isTrue();
    }

    @Test
    void futureAndHistoricalEmployeesDoNotBlockDepartmentDeactivation() throws Exception {
        Map<String, Object> future = employeeBody(operations);
        future.put("hireDate", TODAY.plusDays(1).toString());
        long employeeId = createEmployee(future).path("id").longValue();
        Map<String, Object> historical = employeeBody(operations);
        historical.put("terminationDate", TODAY.minusDays(1).toString());
        createEmployee(historical);

        updateDepartment(operations, "OPS", "Operaciones", false).andExpect(status().isOk())
                .andExpect(jsonPath("$.activeEmployeeCount").value(0));
        request(get(EMPLOYEES + "/{id}", employeeId), "RRHH").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UPCOMING"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM employees WHERE department_id = ?",
                Integer.class, operations)).isEqualTo(2);
    }

    @Test
    void inactiveDepartmentsRejectNewAssignmentsButExistingEmployeesRemainEditable() throws Exception {
        Map<String, Object> upcoming = employeeBody(operations);
        upcoming.put("hireDate", TODAY.plusDays(1).toString());
        long existing = createEmployee(upcoming).path("id").longValue();
        updateDepartment(operations, "OPS", "Operaciones", false).andExpect(status().isOk());

        postJson(EMPLOYEES, employeeBody(operations), "RRHH").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DEPARTMENT_INACTIVE"));
        upcoming.put("jobTitle", "Coordinadora");
        putJson(EMPLOYEES + "/" + existing, upcoming, "RRHH").andExpect(status().isOk())
                .andExpect(jsonPath("$.jobTitle").value("Coordinadora"));

        Map<String, Object> moving = employeeBody(technology);
        long other = createEmployee(moving).path("id").longValue();
        moving.put("departmentId", operations);
        putJson(EMPLOYEES + "/" + other, moving, "RRHH").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DEPARTMENT_INACTIVE"));
        assertThat(jdbc.queryForObject("SELECT department_id FROM employees WHERE id = ?", Long.class, other))
                .isEqualTo(technology);
    }

    @Test
    void departmentCodeAndNameAreUniqueRegardlessOfCaseOnCreateAndUpdate() throws Exception {
        postJson(DEPARTMENTS, Map.of("code", "ops", "name", "Otra área"), "RRHH")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DEPARTMENT_CODE_EXISTS"));
        postJson(DEPARTMENTS, Map.of("code", "NEW", "name", "oPeRaCiOnEs"), "RRHH")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DEPARTMENT_NAME_EXISTS"));
        updateDepartment(technology, "ops", "Tecnología", true).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DEPARTMENT_CODE_EXISTS"));
        updateDepartment(technology, "TEC", "OPERACIONES", true).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DEPARTMENT_NAME_EXISTS"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM departments", Integer.class)).isEqualTo(2);
    }

    @Test
    void databaseAlsoPreventsCaseInsensitiveDepartmentDuplicates() {
        assertThatThrownBy(() -> jdbc.update("INSERT INTO departments (code, name) VALUES ('ops', 'Otra área')"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO departments (code, name) VALUES ('NEW', 'OPERACIONES')"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM departments", Integer.class)).isEqualTo(2);
    }

    @Test
    void concurrentRequestsCannotCreateDepartmentsWithTheSameCode() throws Exception {
        ExecutorService requests = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<MockHttpServletResponse> first = requests.submit(() -> {
                start.await();
                return postJson(DEPARTMENTS, Map.of("code", "NEW", "name", "Área uno"), "RRHH")
                        .andReturn().getResponse();
            });
            Future<MockHttpServletResponse> second = requests.submit(() -> {
                start.await();
                return postJson(DEPARTMENTS, Map.of("code", "new", "name", "Área dos"), "ADMIN")
                        .andReturn().getResponse();
            });
            start.countDown();
            MockHttpServletResponse firstResponse = first.get(10, TimeUnit.SECONDS);
            MockHttpServletResponse secondResponse = second.get(10, TimeUnit.SECONDS);
            assertThat(List.of(firstResponse.getStatus(), secondResponse.getStatus()))
                    .containsExactlyInAnyOrder(201, 409);
            MockHttpServletResponse conflict = firstResponse.getStatus() == 409 ? firstResponse : secondResponse;
            assertThat(json.readTree(conflict.getContentAsString(StandardCharsets.UTF_8)).path("code").textValue())
                    .isEqualTo("DEPARTMENT_CODE_EXISTS");
            assertThat(jdbc.queryForObject("SELECT count(*) FROM departments WHERE upper(code) = 'NEW'", Integer.class))
                    .isEqualTo(1);
        } finally {
            requests.shutdownNow();
        }
    }

    @ParameterizedTest
    @MethodSource("invalidEmployeeFields")
    void invalidEmployeeDataIsRejectedBeforePostgresqlCanRoundOrStoreIt(String field, Object invalid) throws Exception {
        Map<String, Object> body = employeeBody(operations);
        body.put(field, invalid);
        postJson(EMPLOYEES, body, "RRHH").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM employees", Integer.class)).isZero();
    }

    @Test
    void zeroAmountsAndTheExactSupportedMonetaryBoundaryAreAccepted() throws Exception {
        Map<String, Object> body = employeeBody(operations);
        body.put("annualGrossSalary", BigDecimal.ZERO);
        body.put("annualSalarySupplements", BigDecimal.ZERO);
        body.put("workloadPercentage", BigDecimal.ZERO);
        createEmployee(body);
        body.put("annualGrossSalary", new BigDecimal("9999999999.99"));
        body.put("annualSalarySupplements", new BigDecimal("9999999999.99"));
        body.put("workloadPercentage", new BigDecimal("100.00"));
        JsonNode maximum = createEmployee(body);
        assertThat(maximum.path("annualGrossSalary").decimalValue()).isEqualByComparingTo("9999999999.99");
        assertThat(maximum.path("workloadPercentage").decimalValue()).isEqualByComparingTo("100.00");
    }

    @Test
    void invalidUpdatesDoNotChangePreviouslyStoredEmployeeData() throws Exception {
        Map<String, Object> body = employeeBody(operations);
        long id = createEmployee(body).path("id").longValue();
        body.put("annualGrossSalary", new BigDecimal("123.456"));
        putJson(EMPLOYEES + "/" + id, body, "RRHH").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(jdbc.queryForObject("SELECT annual_gross_salary FROM employees WHERE id = ?", BigDecimal.class, id))
                .isEqualByComparingTo("30000.00");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void departmentIdentifiersMustBeIntegersWithoutSilentTruncation(boolean fractional) throws Exception {
        Map<String, Object> body = employeeBody(operations);
        if (fractional) {
            body.put("departmentId", BigDecimal.valueOf(operations).add(new BigDecimal("0.9")));
            postJson(EMPLOYEES, body, "RRHH").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
            assertThat(jdbc.queryForObject("SELECT count(*) FROM employees", Integer.class)).isZero();
        } else {
            postJson(EMPLOYEES, body, "RRHH").andExpect(status().isCreated())
                    .andExpect(jsonPath("$.departmentId").value(operations));
            assertThat(jdbc.queryForObject("SELECT count(*) FROM employees", Integer.class)).isEqualTo(1);
        }
    }

    @Test
    void missingEntitiesAndInvalidIdentifiersHaveExplicitErrors() throws Exception {
        request(get(DEPARTMENTS + "/{id}", Long.MAX_VALUE), "RRHH").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DEPARTMENT_NOT_FOUND"));
        request(get(EMPLOYEES + "/{id}", Long.MAX_VALUE), "RRHH").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("EMPLOYEE_NOT_FOUND"));
        postJson(EMPLOYEES, employeeBody(Long.MAX_VALUE), "RRHH").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DEPARTMENT_NOT_FOUND"));
        putJson(EMPLOYEES + "/" + Long.MAX_VALUE, employeeBody(operations), "RRHH")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("EMPLOYEE_NOT_FOUND"));
        updateDepartment(Long.MAX_VALUE, "MISSING", "Ausente", true).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DEPARTMENT_NOT_FOUND"));
        for (String id : List.of("0", "-1", "not-a-number")) {
            request(get(EMPLOYEES + "/" + id), "RRHH").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
        request(get(EMPLOYEES).param("status", "INVALID"), "RRHH").andExpect(status().isBadRequest());
        request(get(EMPLOYEES).param("departmentId", "0"), "RRHH").andExpect(status().isBadRequest());
    }

    private static Stream<Arguments> invalidEmployeeFields() {
        return Stream.of(
                Arguments.of("firstName", " "),
                Arguments.of("lastName", " "),
                Arguments.of("jobTitle", " "),
                Arguments.of("departmentId", 0),
                Arguments.of("annualGrossSalary", new BigDecimal("-0.01")),
                Arguments.of("annualSalarySupplements", new BigDecimal("-0.01")),
                Arguments.of("annualGrossSalary", new BigDecimal("123.456")),
                Arguments.of("annualSalarySupplements", new BigDecimal("123.456")),
                Arguments.of("annualGrossSalary", new BigDecimal("10000000000.00")),
                Arguments.of("annualSalarySupplements", new BigDecimal("10000000000.00")),
                Arguments.of("workloadPercentage", new BigDecimal("-0.01")),
                Arguments.of("workloadPercentage", new BigDecimal("100.01")),
                Arguments.of("workloadPercentage", new BigDecimal("50.001")),
                Arguments.of("hireDate", null),
                Arguments.of("hireDate", "not-a-date"),
                Arguments.of("terminationDate", TODAY.minusYears(3).toString()));
    }

    private Map<String, Object> employeeBody(long departmentId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("firstName", "Marta");
        body.put("lastName", "García");
        body.put("departmentId", departmentId);
        body.put("jobTitle", "Técnica de operaciones");
        body.put("annualGrossSalary", new BigDecimal("30000.00"));
        body.put("annualSalarySupplements", new BigDecimal("2000.00"));
        body.put("workloadPercentage", new BigDecimal("100.00"));
        body.put("hireDate", TODAY.minusYears(2).toString());
        body.put("terminationDate", null);
        return body;
    }

    private JsonNode createEmployee(Map<String, Object> body) throws Exception {
        return read(postJson(EMPLOYEES, body, "RRHH").andExpect(status().isCreated()));
    }

    private ResultActions updateDepartment(long id, String code, String name, boolean active) throws Exception {
        return putJson(DEPARTMENTS + "/" + id, Map.of("code", code, "name", name, "active", active), "RRHH");
    }

    private ResultActions postJson(String path, Object body, String role) throws Exception {
        return request(post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body)), role);
    }

    private ResultActions putJson(String path, Object body, String role) throws Exception {
        return request(put(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body)), role);
    }

    private ResultActions request(MockHttpServletRequestBuilder request, String role) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION,
                "Bearer " + (role.equals("ADMIN") ? "admin-token" : "rrhh-token")));
    }

    private JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static List<Long> ids(JsonNode employees) {
        List<Long> ids = new ArrayList<>();
        employees.forEach(employee -> ids.add(employee.path("id").longValue()));
        return ids;
    }

    private static OAuth2AuthenticatedPrincipal principal(String role) {
        return new DefaultOAuth2AuthenticatedPrincipal(
                "42", Map.of("userId", 42L, "sessionId", 7L, "role", role),
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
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
