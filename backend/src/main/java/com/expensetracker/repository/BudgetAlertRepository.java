package com.expensetracker.repository;

import com.expensetracker.entity.BudgetAlert;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BudgetAlertRepository extends JpaRepository<BudgetAlert, Long> {
    Optional<BudgetAlert> findByThresholdPercent(Integer thresholdPercent);
}
