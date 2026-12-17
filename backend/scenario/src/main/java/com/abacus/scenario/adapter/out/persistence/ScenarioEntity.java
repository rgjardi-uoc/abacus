package com.abacus.scenario.adapter.out.persistence;

import com.abacus.scenario.domain.Scenario;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "scenarios")
public class ScenarioEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "budget_id", nullable = false)
    private Long budgetId;
    @Column(nullable = false, length = 150)
    private String name;
    @Column(columnDefinition = "text")
    private String description;
    @Column(name = "created_by_user_id", nullable = false)
    private Long createdByUserId;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @OneToMany(mappedBy = "scenario", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("effectiveDate ASC, id ASC")
    private List<ScenarioAdjustmentEntity> adjustments = new ArrayList<>();

    protected ScenarioEntity() { }

    static ScenarioEntity from(Scenario scenario) {
        ScenarioEntity entity = new ScenarioEntity();
        entity.id = scenario.id();
        entity.budgetId = scenario.budgetId();
        entity.name = scenario.name();
        entity.description = scenario.description();
        entity.createdByUserId = scenario.createdByUserId();
        entity.createdAt = scenario.createdAt();
        scenario.adjustments().forEach(adjustment -> entity.adjustments.add(ScenarioAdjustmentEntity.from(adjustment, entity)));
        return entity;
    }

    Scenario toDomain() {
        return new Scenario(id, budgetId, name, description, createdByUserId, createdAt,
                adjustments.stream().map(ScenarioAdjustmentEntity::toDomain).toList());
    }
}
