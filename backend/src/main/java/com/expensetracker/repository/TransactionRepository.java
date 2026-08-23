package com.expensetracker.repository;

import com.expensetracker.entity.Transaction;
import com.expensetracker.entity.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    List<Transaction> findByDateBetween(LocalDate from, LocalDate to);

    List<Transaction> findByDateBetweenAndType(LocalDate from, LocalDate to, TransactionType type);

    boolean existsByExternalRef(String externalRef);

    /** Candidate rows for cross-channel de-duplication: same money, same direction, nearby date. */
    List<Transaction> findByAmountAndTypeAndDateBetween(
            BigDecimal amount, TransactionType type, LocalDate from, LocalDate to);

    /**
     * Detaches a category from every transaction referencing it, so the category
     * can be deleted without tripping the foreign key.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Transaction t set t.category = null where t.category.id = :categoryId")
    int clearCategory(@Param("categoryId") Long categoryId);

    /** Same idea for a recurring rule that is about to be deleted. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Transaction t set t.recurring = null where t.recurring.id = :recurringId")
    int clearRecurring(@Param("recurringId") Long recurringId);
}
