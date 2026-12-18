package com.kisansetu.repository;

import com.kisansetu.entity.CropLossAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CropLossAttachmentRepository extends JpaRepository<CropLossAttachment, Long> {
    List<CropLossAttachment> findByApplicationIdOrderByCreatedAtAscIdAsc(Long applicationId);
    Optional<CropLossAttachment> findByIdAndApplicationId(Long id, Long applicationId);
}
