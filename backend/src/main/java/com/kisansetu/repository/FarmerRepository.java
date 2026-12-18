package com.kisansetu.repository;

import com.kisansetu.entity.Farmer;
import com.kisansetu.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FarmerRepository extends JpaRepository<Farmer, Long> {
    Optional<Farmer> findByUser(User user);
    Optional<Farmer> findByUserId(Long userId);

    @Query(value = "SELECT f FROM Farmer f JOIN FETCH f.user u " +
                   "WHERE LOWER(u.role) = 'farmer' " +
                   "AND (:search = '' OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%')) " +
                   "     OR LOWER(u.username) LIKE LOWER(CONCAT('%', :search, '%')) " +
                   "     OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :search, '%')) " +
                   "     OR LOWER(u.mobile) LIKE LOWER(CONCAT('%', :search, '%')) " +
                   "     OR LOWER(COALESCE(f.village, '')) LIKE LOWER(CONCAT('%', :search, '%')) " +
                   "     OR LOWER(COALESCE(f.taluka, '')) LIKE LOWER(CONCAT('%', :search, '%'))) " +
                   "AND (:state = '' OR LOWER(f.state) = LOWER(:state)) " +
                   "AND (:district = '' OR LOWER(f.district) = LOWER(:district)) " +
                   "AND (:active IS NULL OR u.active = :active) " +
                   "AND (:isDemo IS NULL OR COALESCE(u.isDemo, false) = :isDemo) " +
                   "AND (:crop = '' OR EXISTS (SELECT 1 FROM FarmerCurrentCrop c WHERE c.farmer = f AND c.archivedToPrevious = false AND LOWER(c.cropName) LIKE LOWER(CONCAT('%', :crop, '%'))) " +
                   "     OR EXISTS (SELECT 1 FROM FarmerPreviousCrop p WHERE p.farmer = f AND LOWER(p.cropName) LIKE LOWER(CONCAT('%', :crop, '%'))))",
           countQuery = "SELECT COUNT(f) FROM Farmer f JOIN f.user u " +
                   "WHERE LOWER(u.role) = 'farmer' " +
                   "AND (:search = '' OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%')) " +
                   "     OR LOWER(u.username) LIKE LOWER(CONCAT('%', :search, '%')) " +
                   "     OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :search, '%')) " +
                   "     OR LOWER(u.mobile) LIKE LOWER(CONCAT('%', :search, '%')) " +
                   "     OR LOWER(COALESCE(f.village, '')) LIKE LOWER(CONCAT('%', :search, '%')) " +
                   "     OR LOWER(COALESCE(f.taluka, '')) LIKE LOWER(CONCAT('%', :search, '%'))) " +
                   "AND (:state = '' OR LOWER(f.state) = LOWER(:state)) " +
                   "AND (:district = '' OR LOWER(f.district) = LOWER(:district)) " +
                   "AND (:active IS NULL OR u.active = :active) " +
                   "AND (:isDemo IS NULL OR COALESCE(u.isDemo, false) = :isDemo) " +
                   "AND (:crop = '' OR EXISTS (SELECT 1 FROM FarmerCurrentCrop c WHERE c.farmer = f AND c.archivedToPrevious = false AND LOWER(c.cropName) LIKE LOWER(CONCAT('%', :crop, '%'))) " +
                   "     OR EXISTS (SELECT 1 FROM FarmerPreviousCrop p WHERE p.farmer = f AND LOWER(p.cropName) LIKE LOWER(CONCAT('%', :crop, '%'))))")
    Page<Farmer> searchFarmersFiltered(
            @Param("search") String search,
            @Param("state") String state,
            @Param("district") String district,
            @Param("active") Boolean active,
            @Param("isDemo") Boolean isDemo,
            @Param("crop") String crop,
            Pageable pageable);

    default Page<Farmer> searchFarmers(String search, String state, String district, Boolean active, Pageable pageable) {
        return searchFarmersFiltered(search, state, district, active, null, "", pageable);
    }

    @Query("SELECT f FROM Farmer f JOIN FETCH f.user u WHERE LOWER(u.role) = 'farmer' ORDER BY f.createdAt DESC")
    List<Farmer> findAllFarmersWithUser();

    @Query("SELECT DISTINCT TRIM(f.state) FROM Farmer f WHERE f.state IS NOT NULL AND TRIM(f.state) <> '' ORDER BY TRIM(f.state)")
    List<String> findDistinctStates();

    @Query("SELECT DISTINCT TRIM(f.district) FROM Farmer f WHERE f.district IS NOT NULL AND TRIM(f.district) <> '' ORDER BY TRIM(f.district)")
    List<String> findDistinctDistricts();
}
