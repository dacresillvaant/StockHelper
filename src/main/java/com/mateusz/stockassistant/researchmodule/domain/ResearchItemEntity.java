package com.mateusz.stockassistant.researchmodule.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.List;

/**
 * One captured research link. Mirrors {@code V5__create_research_item.sql} exactly (ddl-auto: validate).
 */
@Entity
@Table(name = "research_item", uniqueConstraints = {
        @UniqueConstraint(name = "uk_research_item_telegram_message", columnNames = {"telegram_chat_id", "telegram_message_id"}),
        @UniqueConstraint(name = "uk_research_item_normalized_url", columnNames = {"normalized_url"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResearchItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDateTime createdDate;

    private LocalDateTime modifiedDate;

    // capture (Telegram)
    private Long telegramChatId;

    private Long telegramMessageId;

    @Column(nullable = false, columnDefinition = "text")
    private String url;

    @Column(nullable = false, columnDefinition = "text")
    private String normalizedUrl;

    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private ResearchSource source;

    @Column(columnDefinition = "text")
    private String userNote;

    // content extraction
    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ContentStatus contentStatus = ContentStatus.PENDING;

    @Column(columnDefinition = "text")
    private String contentTitle;

    @Column(columnDefinition = "text")
    private String contentText;

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private ContentFetchedVia contentFetchedVia;

    private LocalDateTime contentFetchedDate;

    @Builder.Default
    @Column(nullable = false)
    private int contentAttempts = 0;

    // AI analysis
    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AiStatus aiStatus = AiStatus.PENDING;

    @Column(columnDefinition = "text")
    private String title;

    @Column(columnDefinition = "text")
    private String summary;

    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private ResearchCategory category;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "text[]")
    private List<String> tags;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "text[]")
    private List<String> companies;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "text[]")
    private List<String> tickers;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> keyClaims;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> risksAndContradictions;

    /** Raw JSON from the AI provider, stored as-is. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String aiRawResponse;

    @Column(length = 64)
    private String aiProvider;

    @Column(length = 128)
    private String aiModel;

    @Column(length = 32)
    private String aiPromptVersion;

    private LocalDateTime aiProcessedDate;

    @Builder.Default
    @Column(nullable = false)
    private int aiAttempts = 0;

    // retries and failures
    /** Null means "eligible now". */
    private LocalDateTime nextAttemptDate;

    @Column(columnDefinition = "text")
    private String lastError;

    @Builder.Default
    @Column(nullable = false)
    private boolean failureNotified = false;
}
