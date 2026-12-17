package com.abacus.budget.adapter.in.rest;

import com.abacus.budget.application.BudgetPreparation;
import com.abacus.budget.application.port.in.BudgetUseCase;
import com.abacus.budget.domain.CostBreakdown;
import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/budgets")
public class BudgetController {

    private final BudgetUseCase budgets;

    public BudgetController(BudgetUseCase budgets) {
        this.budgets = budgets;
    }

    @GetMapping
    public List<BudgetSummaryView> listBudgets() {
        return budgets.listBudgets().stream().map(BudgetSummaryView::from).toList();
    }

    @GetMapping("/{id}")
    public BudgetDetailView getBudget(@PathVariable Long id) {
        return BudgetDetailView.from(budgets.getBudget(id));
    }

    @GetMapping("/{id}/snapshot")
    public BudgetSnapshotView getSnapshot(@PathVariable Long id) {
        return BudgetSnapshotView.from(budgets.getSnapshot(id));
    }

    @PostMapping
    public ResponseEntity<BudgetDetailView> createBudget(@RequestBody CreateBudgetRequest request,
                                                        BearerTokenAuthentication authentication) {
        Long creatorId = ((Number) authentication.getTokenAttributes().get("userId")).longValue();
        BudgetDetailView detail = BudgetDetailView.from(budgets.createBudget(request.budgetYear(),
                request.annualCostLimit(), request.description(), creatorId, authentication.getToken().getTokenValue()));
        return ResponseEntity.created(URI.create("/api/budgets/" + detail.id())).body(detail);
    }

    @GetMapping("/preparation")
    public BudgetPreparation preparation() {
        return budgets.preparation();
    }

    @GetMapping("/current-costs")
    public CostBreakdown currentCosts(BearerTokenAuthentication authentication) {
        return budgets.currentCosts(authentication.getToken().getTokenValue());
    }

    public record CreateBudgetRequest(Integer budgetYear, BigDecimal annualCostLimit, String description) {
    }
}
