package com.abacus.workforce.adapter.out.persistence;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmployeeSpringDataRepository extends JpaRepository<EmployeeEntity, Long> {

    @Query("select e.departmentId, count(e) from EmployeeEntity e where e.hireDate <= :today"
            + " and (e.terminationDate is null or e.terminationDate >= :today) group by e.departmentId")
    List<Object[]> countActiveByDepartment(@Param("today") LocalDate today);

    @Query("select count(e) from EmployeeEntity e where e.departmentId = :departmentId and e.hireDate <= :today"
            + " and (e.terminationDate is null or e.terminationDate >= :today)")
    long countActiveByDepartment(@Param("departmentId") Long departmentId, @Param("today") LocalDate today);
}
