package com.abacus.budget.adapter.out.persistence;

import com.abacus.budget.domain.Budget;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "budgets")
public class BudgetEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "budget_year", nullable = false)
    private int budgetYear;

    @Column(length = 150)
    private String description;

    @Column(name = "annual_cost_limit", nullable = false, precision = 14, scale = 2)
    private BigDecimal annualCostLimit;

    @Column(name = "applied_employer_contribution_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal appliedEmployerContributionPercentage;

    @Column(name = "total_annual_cost", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAnnualCost;

    @Column(name = "created_by_user_id", nullable = false)
    private Long createdByUserId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "budget", cascade = CascadeType.ALL)
    @OrderBy("sourceEmployeeId ASC")
    private List<BudgetLineEntity> lines = new ArrayList<>();

    protected BudgetEntity() {
    }

    static BudgetEntity from(Budget budget) {
        BudgetEntity entity = new BudgetEntity();
        entity.id = budget.id();
        entity.budgetYear = budget.budgetYear();
        entity.description = budget.description();
        entity.annualCostLimit = budget.annualCostLimit();
        entity.appliedEmployerContributionPercentage = budget.appliedEmployerContributionPercentage();
        entity.totalAnnualCost = budget.totalAnnualCost();
        entity.createdByUserId = budget.createdByUserId();
        entity.createdAt = budget.createdAt();
        budget.lines().forEach(line -> entity.lines.add(BudgetLineEntity.from(line, entity)));
        return entity;
    }

    Budget toDomain() {
        return new Budget(id, budgetYear, annualCostLimit, appliedEmployerContributionPercentage, totalAnnualCost,
                createdByUserId, createdAt, lines.stream().map(BudgetLineEntity::toDomain).toList(), description);
    }
}
