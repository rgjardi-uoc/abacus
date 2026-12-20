package com.abacus.workforce.adapter.out.persistence;

import com.abacus.workforce.application.port.out.EmployeeRepository;
import com.abacus.workforce.domain.Employee;
import com.abacus.workforce.domain.EmployeeStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;

@Repository
public class EmployeeJpaAdapter implements EmployeeRepository {

    private final EmployeeSpringDataRepository repository;
    private final EntityManager entityManager;

    public EmployeeJpaAdapter(EmployeeSpringDataRepository repository, EntityManager entityManager) {
        this.repository = repository;
        this.entityManager = entityManager;
    }

    @Override
    public List<Employee> findAll(String search, Long departmentId, EmployeeStatus status, LocalDate today) {
        StringBuilder jpql = new StringBuilder("select e from EmployeeEntity e where 1 = 1");
        if (search != null) {
            jpql.append(" and (lower(e.firstName) like :search"
                    + " or lower(e.lastName) like :search"
                    + " or lower(concat(concat(e.firstName, ' '), e.lastName)) like :search"
                    + " or lower(e.jobTitle) like :search)");
        }
        if (departmentId != null) {
            jpql.append(" and e.departmentId = :departmentId");
        }
        if (status != null) {
            String statusCondition = switch (status) {
                case ACTIVE -> " and e.hireDate <= :today and (e.terminationDate is null or e.terminationDate >= :today)";
                case UPCOMING -> " and e.hireDate > :today";
                case TERMINATED -> " and e.terminationDate < :today";
            };
            jpql.append(statusCondition);
        }
        jpql.append(" order by lower(e.lastName), lower(e.firstName), e.id");
        TypedQuery<EmployeeEntity> query = entityManager.createQuery(jpql.toString(), EmployeeEntity.class);
        if (search != null) {
            query.setParameter("search", "%" + search.toLowerCase(Locale.ROOT) + "%");
        }
        if (departmentId != null) {
            query.setParameter("departmentId", departmentId);
        }
        if (status != null) {
            query.setParameter("today", today);
        }
        return query.getResultList().stream().map(EmployeeEntity::toDomain).toList();
    }

    @Override
    public Optional<Employee> findById(Long id) {
        return repository.findById(id).map(EmployeeEntity::toDomain);
    }

    @Override
    public Map<Long, Long> countActiveByDepartment(LocalDate today) {
        return repository.countActiveByDepartment(today).stream()
                .collect(Collectors.toMap(row -> (Long) row[0], row -> (Long) row[1]));
    }

    @Override
    public long countActiveByDepartment(Long departmentId, LocalDate today) {
        return repository.countActiveByDepartment(departmentId, today);
    }

    @Override
    public Employee save(Employee employee) {
        return repository.saveAndFlush(EmployeeEntity.from(employee)).toDomain();
    }
}
