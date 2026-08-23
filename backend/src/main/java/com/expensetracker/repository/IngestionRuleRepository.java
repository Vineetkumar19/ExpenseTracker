package com.expensetracker.repository;

import com.expensetracker.entity.IngestionChannel;
import com.expensetracker.entity.IngestionRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface IngestionRuleRepository extends JpaRepository<IngestionRule, Long> {

    List<IngestionRule> findByActiveTrueAndChannel(IngestionChannel channel);

    Optional<IngestionRule> findByNameIgnoreCaseAndChannel(String name, IngestionChannel channel);

    long countByChannel(IngestionChannel channel);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update IngestionRule r set r.defaultCategory = null where r.defaultCategory.id = :categoryId")
    int clearDefaultCategory(@Param("categoryId") Long categoryId);
}
