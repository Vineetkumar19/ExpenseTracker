package com.expensetracker.repository;

import com.expensetracker.entity.RecurringPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RecurringPaymentRepository extends JpaRepository<RecurringPayment, Long> {

    List<RecurringPayment> findByActiveTrue();

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update RecurringPayment r set r.category = null where r.category.id = :categoryId")
    int clearCategory(@Param("categoryId") Long categoryId);
}
