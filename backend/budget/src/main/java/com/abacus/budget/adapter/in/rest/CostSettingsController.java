package com.abacus.budget.adapter.in.rest;

import com.abacus.budget.application.port.in.CostSettingsUseCase;
import com.abacus.budget.domain.CostSettings;
import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/cost-settings")
public class CostSettingsController {

    private final CostSettingsUseCase settings;

    public CostSettingsController(CostSettingsUseCase settings) {
        this.settings = settings;
    }

    @GetMapping
    public CostSettingsView getCurrent() {
        return CostSettingsView.from(settings.getCurrent());
    }

    @PutMapping
    public CostSettingsView update(@RequestBody UpdateCostSettingsRequest request) {
        return CostSettingsView.from(settings.update(request.employerContributionPercentage()));
    }

    public record UpdateCostSettingsRequest(BigDecimal employerContributionPercentage) {
    }

    public record CostSettingsView(Long id, BigDecimal employerContributionPercentage, Instant updatedAt) {

        static CostSettingsView from(CostSettings settings) {
            return new CostSettingsView(settings.id(), settings.employerContributionPercentage(), settings.updatedAt());
        }
    }
}
