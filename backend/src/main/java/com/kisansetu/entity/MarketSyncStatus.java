package com.kisansetu.entity;

import javax.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "market_sync_status")
public class MarketSyncStatus {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "source_name", nullable = false, length = 80)
    private String sourceName;

    @Column(name = "resource_id", length = 80)
    private String resourceId;

    @Column(name = "last_sync_attempt_at", nullable = false)
    private LocalDateTime lastSyncAttemptAt;

    @Column(name = "last_successful_sync_at")
    private LocalDateTime lastSuccessfulSyncAt;

    @Column(name = "latest_reporting_date")
    private LocalDate latestReportingDate;

    @Column(name = "records_fetched")
    private Integer recordsFetched = 0;

    @Column(name = "records_inserted")
    private Integer recordsInserted = 0;

    @Column(name = "records_skipped_duplicate")
    private Integer recordsSkippedDuplicate = 0;

    @Column(length = 30)
    private String status;

    @Column(length = 500)
    private String message;

    public MarketSyncStatus() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }

    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }

    public LocalDateTime getLastSyncAttemptAt() { return lastSyncAttemptAt; }
    public void setLastSyncAttemptAt(LocalDateTime lastSyncAttemptAt) { this.lastSyncAttemptAt = lastSyncAttemptAt; }

    public LocalDateTime getLastSuccessfulSyncAt() { return lastSuccessfulSyncAt; }
    public void setLastSuccessfulSyncAt(LocalDateTime lastSuccessfulSyncAt) { this.lastSuccessfulSyncAt = lastSuccessfulSyncAt; }

    public LocalDate getLatestReportingDate() { return latestReportingDate; }
    public void setLatestReportingDate(LocalDate latestReportingDate) { this.latestReportingDate = latestReportingDate; }

    public Integer getRecordsFetched() { return recordsFetched; }
    public void setRecordsFetched(Integer recordsFetched) { this.recordsFetched = recordsFetched; }

    public Integer getRecordsInserted() { return recordsInserted; }
    public void setRecordsInserted(Integer recordsInserted) { this.recordsInserted = recordsInserted; }

    public Integer getRecordsSkippedDuplicate() { return recordsSkippedDuplicate; }
    public void setRecordsSkippedDuplicate(Integer recordsSkippedDuplicate) { this.recordsSkippedDuplicate = recordsSkippedDuplicate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}

