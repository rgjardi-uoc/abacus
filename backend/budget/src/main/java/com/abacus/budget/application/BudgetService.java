package com.abacus.budget.application;

import com.abacus.budget.application.port.in.BudgetUseCase;
import com.abacus.budget.application.port.out.BudgetRepository;
import com.abacus.budget.application.port.out.CostSettingsRepository;
import com.abacus.budget.application.port.out.WorkforceClient;
import com.abacus.budget.domain.Budget;
import com.abacus.budget.domain.BudgetError;
import com.abacus.budget.domain.BudgetException;
import com.abacus.budget.domain.BudgetLine;
import com.abacus.budget.domain.BudgetValidation;
import com.abacus.budget.domain.CostBreakdown;
import com.abacus.budget.domain.CostCalculator;
import com.abacus.budget.domain.CostSettings;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Year;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BudgetService implements BudgetUseCase {

    private static final Logger LOGGER = LoggerFactory.getLogger(BudgetService.class);
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Europe/Madrid");

    private final BudgetRepository budgets;
    private final CostSettingsRepository settings;
    private final WorkforceClient workforce;
    private final CostCalculator calculator;
    private final Clock clock;

    public BudgetService(BudgetRepository budgets, CostSettingsRepository settings, WorkforceClient workforce,
                         CostCalculator calculator, Clock clock) {
        this.budgets = budgets;
        this.settings = settings;
        this.workforce = workforce;
        this.calculator = calculator;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Budget> listBudgets() {
        return budgets.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public BudgetDetails getBudget(Long id) {
        Budget budget = findBudget(id);
        CostBreakdown costs = calculator.calculate(budget.budgetYear(), budget.appliedEmployerContributionPercentage(),
                budget.lines());
        return new BudgetDetails(budget, costs);
    }

    @Override
    @Transactional(readOnly = true)
    public Budget getSnapshot(Long id) {
        return findBudget(id);
    }

    @Override
    @Transactional
    public BudgetDetails createBudget(Integer budgetYear, BigDecimal annualCostLimit, String description,
                                      Long createdByUserId, String accessToken) {
        int year = BudgetValidation.year(budgetYear);
        BigDecimal limit = BudgetValidation.annualLimit(annualCostLimit);
        String normalizedDescription = BudgetValidation.description(description);
        BudgetValidation.positiveId("createdByUserId", createdByUserId);
        CostSettings current = currentSettings();
        List<BudgetLine> lines = workforce.getEmployees(accessToken).stream().filter(line -> line.overlaps(year)).toList();
        if (lines.isEmpty()) {
            throw new BudgetException(BudgetError.NO_EMPLOYEES_FOR_YEAR,
                    "There are no employees with activity during this budget year.");
        }
        CostBreakdown costs = calculator.calculate(year, current.employerContributionPercentage(), lines);
        Budget saved = budgets.save(new Budget(null, year, limit, current.employerContributionPercentage(),
                costs.totalAnnualCost(), createdByUserId, clock.instant().truncatedTo(ChronoUnit.MICROS), lines,
                normalizedDescription));
        LOGGER.info("Presupuesto del ejercicio {} creado con id {}", year, saved.id());
        return new BudgetDetails(saved, costs);
    }

    @Override
    @Transactional(readOnly = true)
    public BudgetPreparation preparation() {
        return new BudgetPreparation(currentYear(), currentSettings().employerContributionPercentage());
    }

    @Override
    @Transactional(readOnly = true)
    public CostBreakdown currentCosts(String accessToken) {
        CostSettings current = currentSettings();
        return calculator.calculate(currentYear(), current.employerContributionPercentage(), workforce.getEmployees(accessToken));
    }

    private Budget findBudget(Long id) {
        BudgetValidation.positiveId("id", id);
        return budgets.findById(id).orElseThrow(() -> new BudgetException(BudgetError.BUDGET_NOT_FOUND,
                "Budget was not found."));
    }

    private CostSettings currentSettings() {
        return settings.findCurrent().orElseThrow(() -> new BudgetException(BudgetError.COST_SETTINGS_NOT_CONFIGURED,
                "Employer contribution settings have not been configured."));
    }

    private int currentYear() {
        return Year.now(clock.withZone(BUSINESS_ZONE)).getValue();
    }
}
