package ru.vivt.creditpipeline.accounts.adapter.persistence.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.vivt.creditpipeline.accounts.adapter.persistence.entity.EmployeeEntity;

public interface EmployeeJpaRepository extends JpaRepository<EmployeeEntity, Long> {

    Optional<EmployeeEntity> findByUserId(Long userId);

    @Query("select employee.user.id from EmployeeEntity employee order by employee.user.id")
    List<Long> findAllUserIds();
}
