package com.kisansetu.repository;

import com.kisansetu.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    Optional<User> findByUsernameIgnoreCase(String username);
    Boolean existsByUsername(String username);
    boolean existsByUsernameIgnoreCase(String username);
    Boolean existsByMobile(String mobile);
    boolean existsByMobileAndIdNot(String mobile, Long id);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);
    boolean existsByRoleIgnoreCase(String role);
    java.util.List<User> findByRoleIgnoreCaseAndActiveTrue(String role);
}

