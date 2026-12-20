package com.abacus.scenario.adapter.out.rest;

import com.abacus.scenario.application.port.out.WorkforceClient;
import com.abacus.scenario.domain.ScenarioError;
import com.abacus.scenario.domain.ScenarioException;
import com.abacus.scenario.domain.ScenarioValidation;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
    public String getDepartmentName(Long departmentId, String accessToken) {
        ScenarioValidation.positiveId("hireDepartmentId", departmentId);
        if (accessToken == null || accessToken.isBlank()) {
            throw new ScenarioException(ScenarioError.UNAUTHORIZED, "Authentication is required.");
        }
        try {
            Department department = restClient.get().uri(baseUri.resolve("/api/workforce/departments/" + departmentId))
                    .headers(headers -> headers.setBearerAuth(accessToken)).retrieve().body(Department.class);
            if (department == null || !departmentId.equals(department.id())) throw unavailable();
            return ScenarioValidation.text("hireDepartmentName", department.name(), 120);
        } catch (RestClientResponseException exception) {
            switch (exception.getStatusCode().value()) {
                case 401 -> throw new ScenarioException(ScenarioError.UNAUTHORIZED, "Authentication is required.");
                case 403 -> throw new ScenarioException(ScenarioError.FORBIDDEN, "Access is denied.");
                case 404 -> throw new ScenarioException(ScenarioError.DEPARTMENT_NOT_FOUND, "Department was not found.");
                default -> {
                    LOGGER.warn("No se pudo consultar el departamento: HTTP {}", exception.getStatusCode().value());
                    throw unavailable();
                }
            }
        } catch (RestClientException exception) {
            LOGGER.warn("No se pudo consultar el departamento de personal", exception);
            throw unavailable();
        } catch (ScenarioException exception) {
            if (exception.code() != ScenarioError.VALIDATION_ERROR) throw exception;
            LOGGER.warn("Los datos recibidos del departamento no son válidos", exception);
            throw unavailable();
        }
    }

    private static ScenarioException unavailable() {
        return new ScenarioException(ScenarioError.WORKFORCE_UNAVAILABLE, "The workforce service is unavailable.");
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Department(Long id, String name) { }
}
