package com.abacus.scenario.application.port.out;

import com.abacus.scenario.domain.Scenario;
import java.util.List;
import java.util.Optional;

public interface ScenarioRepository {
    List<Scenario> findAll();
    Optional<Scenario> findById(Long id);
    Scenario save(Scenario scenario);
}
