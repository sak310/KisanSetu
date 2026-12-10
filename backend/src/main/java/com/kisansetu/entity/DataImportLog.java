package com.kisansetu.entity;

import javax.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "data_import_logs")
public class DataImportLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "import_id")
    private Long importId;

    @Column(name = "source_name", nullable = false, length = 100)
    private String sourceName;

    @Column(name = "dataset_name", nullable = false, length = 160)
    private String datasetName;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "records_imported")
    private Integer recordsImported = 0;

    @Column(name = "records_rejected")
    private Integer recordsRejected = 0;

    @Column(name = "records_skipped_duplicate")
    private Integer recordsSkippedDuplicate = 0;

    @Column(name = "resume_cursor", length = 255)
    private String resumeCursor;

    @Column(name = "import_status", nullable = false, length = 40)
    private String importStatus;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "imported_at")
    private LocalDateTime importedAt = LocalDateTime.now();

    public Long getImportId() { return importId; }
    public void setImportId(Long importId) { this.importId = importId; }
    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public String getDatasetName() { return datasetName; }
    public void setDatasetName(String datasetName) { this.datasetName = datasetName; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public Integer getRecordsImported() { return recordsImported; }
    public void setRecordsImported(Integer recordsImported) { this.recordsImported = recordsImported; }
    public Integer getRecordsRejected() { return recordsRejected; }
    public void setRecordsRejected(Integer recordsRejected) { this.recordsRejected = recordsRejected; }
    public Integer getRecordsSkippedDuplicate() { return recordsSkippedDuplicate; }
    public void setRecordsSkippedDuplicate(Integer recordsSkippedDuplicate) { this.recordsSkippedDuplicate = recordsSkippedDuplicate; }
    public String getResumeCursor() { return resumeCursor; }
    public void setResumeCursor(String resumeCursor) { this.resumeCursor = resumeCursor; }
    public String getImportStatus() { return importStatus; }
    public void setImportStatus(String importStatus) { this.importStatus = importStatus; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public LocalDateTime getImportedAt() { return importedAt; }
    public void setImportedAt(LocalDateTime importedAt) { this.importedAt = importedAt; }
}

