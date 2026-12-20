package com.mateusz.stockassistant.researchmodule.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ResearchItemRepository extends JpaRepository<ResearchItemEntity, Long> {

    Optional<ResearchItemEntity> findByNormalizedUrl(String normalizedUrl);

    boolean existsByTelegramChatIdAndTelegramMessageId(Long telegramChatId, Long telegramMessageId);
}
