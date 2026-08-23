package com.expensetracker.repository;

import com.expensetracker.entity.ProcessedMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProcessedMessageRepository extends JpaRepository<ProcessedMessage, Long> {

    boolean existsByExternalId(String externalId);

    List<ProcessedMessage> findAllByOrderByProcessedAtDesc(Pageable pageable);
}
