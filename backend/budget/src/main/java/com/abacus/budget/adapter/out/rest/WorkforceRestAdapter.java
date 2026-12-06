package com.abacus.budget.adapter.out.rest;

import com.abacus.budget.application.port.out.WorkforceClient;
import com.abacus.budget.domain.BudgetError;
import com.abacus.budget.domain.BudgetException;
import com.abacus.budget.domain.BudgetLine;
import com.abacus.budget.domain.BudgetValidation;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

public class WorkforceRestAdapter implements WorkforceClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(WorkforceRestAdapter.class);

    private final RestClient restClient;
    private final URI baseUri;

    public WorkforceRestAdapter(RestClient restClient, URI baseUri) {
        this.restClient = restClient;
        this.baseUri = baseUri;
    }

    @Override
    public List<BudgetLine> getEmployees(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new BudgetException(BudgetError.UNAUTHORIZED, "Authentication is required.");
        }
        try {
            List<WorkforceEmployee> response = restClient.get()
                    .uri(baseUri.resolve("/api/workforce/employees"))
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .retrieve().body(new ParameterizedTypeReference<List<WorkforceEmployee>>() { });
            if (response == null) {
                throw unavailable();
            }
            List<BudgetLine> lines = new ArrayList<>();
            Set<Long> identifiers = new HashSet<>();
            for (WorkforceEmployee employee : response) {
                if (employee == null) {
                    throw unavailable();
                }
                BudgetLine line = employee.toLine();
                if (!identifiers.add(line.sourceEmployeeId())) {
                    throw unavailable();
                }
                lines.add(line);
            }
            return List.copyOf(lines);
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 401) {
                throw new BudgetException(BudgetError.UNAUTHORIZED, "Authentication is required.");
            }
            if (exception.getStatusCode().value() == 403) {
                throw new BudgetException(BudgetError.FORBIDDEN, "Access is denied.");
            }
            LOGGER.warn("No se pudo consultar el servicio de personal: HTTP {}", exception.getStatusCode().value());
            throw unavailable();
        } catch (RestClientException exception) {
            LOGGER.warn("No se pudo consultar el servicio de personal", exception);
            throw unavailable();
        } catch (BudgetException exception) {
            if (exception.code() != BudgetError.VALIDATION_ERROR) {
                throw exception;
            }
            LOGGER.warn("Los datos recibidos del servicio de personal no son válidos", exception);
            throw unavailable();
        }
    }

    private static BudgetException unavailable() {
        return new BudgetException(BudgetError.WORKFORCE_UNAVAILABLE, "The workforce service is unavailable.");
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record WorkforceEmployee(Long id, String firstName, String lastName, Long departmentId,
                                      String departmentName, BigDecimal annualGrossSalary,
                                      BigDecimal annualSalarySupplements, BigDecimal workloadPercentage,
                                      LocalDate hireDate, LocalDate terminationDate) {

        BudgetLine toLine() {
            String fullName = BudgetValidation.text("firstName", firstName, 80) + " "
                    + BudgetValidation.text("lastName", lastName, 140);
            return new BudgetLine(id, fullName, departmentId, departmentName, annualGrossSalary,
                    annualSalarySupplements, workloadPercentage, hireDate, terminationDate);
        }
    }
}
