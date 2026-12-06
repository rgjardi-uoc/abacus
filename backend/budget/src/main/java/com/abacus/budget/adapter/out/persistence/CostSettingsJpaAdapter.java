package com.abacus.budget.adapter.out.persistence;

import com.abacus.budget.application.port.out.CostSettingsRepository;
import com.abacus.budget.domain.CostSettings;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class CostSettingsJpaAdapter implements CostSettingsRepository {

    private final CostSettingsSpringDataRepository repository;

    public CostSettingsJpaAdapter(CostSettingsSpringDataRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<CostSettings> findCurrent() {
        return repository.findById(1L).map(CostSettingsEntity::toDomain);
    }

    @Override
    public CostSettings save(CostSettings settings) {
        return repository.saveAndFlush(CostSettingsEntity.from(settings)).toDomain();
    }
}
