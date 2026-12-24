package com.streamvault;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface DownloadHistoryRepository extends JpaRepository<DownloadHistory, Long> {
    List<DownloadHistory> findByUsernameIgnoreCaseOrderByDownloadedAtDesc(String username);
    Optional<DownloadHistory> findByIdAndUsernameIgnoreCase(Long id, String username);
    long countByUsernameIgnoreCase(String username);
}
