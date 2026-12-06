package com.abacus.budget.adapter.out.persistence;

import com.abacus.budget.domain.CostSettings;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "cost_settings")
public class CostSettingsEntity {

    @Id
    private Long id;

    @Column(name = "employer_contribution_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal employerContributionPercentage;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CostSettingsEntity() {
    }

    static CostSettingsEntity from(CostSettings settings) {
        CostSettingsEntity entity = new CostSettingsEntity();
        entity.id = settings.id();
        entity.employerContributionPercentage = settings.employerContributionPercentage();
        entity.updatedAt = settings.updatedAt();
        return entity;
    }

    CostSettings toDomain() {
        return new CostSettings(id, employerContributionPercentage, updatedAt);
    }
}
