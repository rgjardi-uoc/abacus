package com.abacus.workforce.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentSpringDataRepository extends JpaRepository<DepartmentEntity, Long> {

    List<DepartmentEntity> findAllByOrderByCodeAscIdAsc();

    Optional<DepartmentEntity> findByCodeIgnoreCase(String code);

    Optional<DepartmentEntity> findByNameIgnoreCase(String name);
}
