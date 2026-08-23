package com.expensetracker.repository;

import com.expensetracker.entity.IngestionChannel;
import com.expensetracker.entity.ProcessedMessage;
import com.expensetracker.entity.ProcessStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

public interface ProcessedMessageRepository extends JpaRepository<ProcessedMessage, Long> {

    boolean existsByExternalId(String externalId);

    List<ProcessedMessage> findAllByOrderByProcessedAtDesc(Pageable pageable);

    /**
     * Clears the idempotency record for rejected messages on one channel so
     * the next sync re-evaluates them against current rules, instead of
     * skipping them forever because they were already "processed" (even
     * though "processed" just meant rejected). Deliberately excludes
     * CREATED/UPGRADED so successful imports are never touched.
     */
    @Modifying
    @Transactional
    @Query("delete from ProcessedMessage m where m.channel = :channel and m.status in :statuses")
    int deleteByChannelAndStatusIn(IngestionChannel channel, Collection<ProcessStatus> statuses);
}
