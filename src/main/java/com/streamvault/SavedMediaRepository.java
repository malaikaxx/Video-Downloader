package com.streamvault;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SavedMediaRepository extends JpaRepository<SavedMedia, Long> {
    List<SavedMedia> findByUsernameIgnoreCaseOrderBySavedAtDesc(String username);
    Optional<SavedMedia> findByIdAndUsernameIgnoreCase(Long id, String username);
    long countByUsernameIgnoreCase(String username);
}
