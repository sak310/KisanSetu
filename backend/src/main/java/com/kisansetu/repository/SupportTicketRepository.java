package com.kisansetu.repository;

import com.kisansetu.entity.SupportTicket;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {

    List<SupportTicket> findByFarmerIdOrderByLastMessageAtDesc(Long farmerId);

    Optional<SupportTicket> findByIdAndFarmerId(Long id, Long farmerId);

    long countByAdminUnreadTrue();

    @Query(value = "SELECT t FROM SupportTicket t JOIN FETCH t.farmer f JOIN FETCH f.user u " +
                   "WHERE (:search = '' OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%')) " +
                   "       OR LOWER(u.username) LIKE LOWER(CONCAT('%', :search, '%')) " +
                   "       OR LOWER(t.subject) LIKE LOWER(CONCAT('%', :search, '%'))) " +
                   "AND (:category = '' OR UPPER(t.category) = UPPER(:category)) " +
                   "AND (:status = '' OR UPPER(t.status) = UPPER(:status)) " +
                   "AND (:fromDt IS NULL OR t.createdAt >= :fromDt) " +
                   "AND (:toDt IS NULL OR t.createdAt <= :toDt)",
           countQuery = "SELECT COUNT(t) FROM SupportTicket t JOIN t.farmer f JOIN f.user u " +
                   "WHERE (:search = '' OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%')) " +
                   "       OR LOWER(u.username) LIKE LOWER(CONCAT('%', :search, '%')) " +
                   "       OR LOWER(t.subject) LIKE LOWER(CONCAT('%', :search, '%'))) " +
                   "AND (:category = '' OR UPPER(t.category) = UPPER(:category)) " +
                   "AND (:status = '' OR UPPER(t.status) = UPPER(:status)) " +
                   "AND (:fromDt IS NULL OR t.createdAt >= :fromDt) " +
                   "AND (:toDt IS NULL OR t.createdAt <= :toDt)")
    Page<SupportTicket> searchTicketsForAdmin(
            @Param("search") String search,
            @Param("category") String category,
            @Param("status") String status,
            @Param("fromDt") LocalDateTime fromDt,
            @Param("toDt") LocalDateTime toDt,
            Pageable pageable);
}
