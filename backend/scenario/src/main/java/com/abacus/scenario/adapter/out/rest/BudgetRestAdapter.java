package com.abacus.scenario.adapter.out.rest;

import com.abacus.scenario.application.port.out.BudgetClient;
import com.abacus.scenario.domain.BudgetSnapshot;
import com.abacus.scenario.domain.ScenarioError;
import com.abacus.scenario.domain.ScenarioException;
import com.abacus.scenario.domain.ScenarioValidation;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

public class BudgetRestAdapter implements BudgetClient {
    private static final Logger LOGGER = LoggerFactory.getLogger(BudgetRestAdapter.class);
    private final RestClient restClient;
    private final URI baseUri;

    public BudgetRestAdapter(RestClient restClient, URI baseUri) {
        this.restClient = restClient;
        this.baseUri = baseUri;
    }

    @Override
    public BudgetSnapshot getSnapshot(Long budgetId, String accessToken) {
        ScenarioValidation.positiveId("budgetId", budgetId);
        if (accessToken == null || accessToken.isBlank()) {
            throw new ScenarioException(ScenarioError.UNAUTHORIZED, "Authentication is required.");
        }
        try {
            BudgetSnapshot snapshot = restClient.get().uri(baseUri.resolve("/api/budgets/" + budgetId + "/snapshot"))
                    .headers(headers -> headers.setBearerAuth(accessToken)).retrieve().body(BudgetSnapshot.class);
            if (snapshot == null || !budgetId.equals(snapshot.id())) throw unavailable();
            return snapshot;
        } catch (RestClientResponseException exception) {
            switch (exception.getStatusCode().value()) {
                case 401 -> throw new ScenarioException(ScenarioError.UNAUTHORIZED, "Authentication is required.");
                case 403 -> throw new ScenarioException(ScenarioError.FORBIDDEN, "Access is denied.");
                case 404 -> throw new ScenarioException(ScenarioError.BUDGET_NOT_FOUND, "Budget was not found.");
                default -> {
                    LOGGER.warn("No se pudo consultar el presupuesto: HTTP {}", exception.getStatusCode().value());
                    throw unavailable();
                }
            }
        } catch (RestClientException exception) {
            LOGGER.warn("No se pudo consultar la fotografía del presupuesto", exception);
            throw unavailable();
        }
    }

    private static ScenarioException unavailable() {
        return new ScenarioException(ScenarioError.BUDGET_UNAVAILABLE, "The budget service is unavailable.");
    }
}
