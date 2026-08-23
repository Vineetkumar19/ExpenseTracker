package com.expensetracker.repository;

import com.expensetracker.entity.PaymentSource;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentSourceRepository extends JpaRepository<PaymentSource, Long> {
    Optional<PaymentSource> findByNameIgnoreCase(String name);
}
