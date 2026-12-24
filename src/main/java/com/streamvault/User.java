package com.streamvault;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 60)
    private String username;

    @Column(nullable = false, unique = true, length = 120)
    private String email;

    @Column(nullable = false)
    private LocalDate birthdate;

    @Column(nullable = false, length = 30)
    private String phoneNumber;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    // Enterprise Profile & Preference fields (nullable-safe for existing SQL Server rows)
    @Column(length = 100)
    private String displayName;

    @Column(length = 30)
    private String role = "PRO_USER";

    @Column(length = 40)
    private String defaultQuality = "best_mp4";

    @Column(length = 20)
    private String themePreference = "dark";

    private Long totalBytesDownloaded = 0L;

    private LocalDateTime lastLoginAt;

    public User() {}

    public String getAvatarInitials() {
        String source = (displayName != null && !displayName.isBlank()) ? displayName : username;
        if (source == null || source.isBlank()) return "SV";
        String[] parts = source.trim().split("\\s+");
        if (parts.length >= 2) {
            return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase();
        }
        return source.substring(0, Math.min(2, source.length())).toUpperCase();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public LocalDate getBirthdate() { return birthdate; }
    public void setBirthdate(LocalDate birthdate) { this.birthdate = birthdate; }
    public String getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getDisplayName() { return displayName != null && !displayName.isBlank() ? displayName : username; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getRole() { return role != null ? role : "PRO_USER"; }
    public void setRole(String role) { this.role = role; }
    public String getDefaultQuality() { return defaultQuality != null ? defaultQuality : "best_mp4"; }
    public void setDefaultQuality(String defaultQuality) { this.defaultQuality = defaultQuality; }
    public String getThemePreference() { return themePreference != null ? themePreference : "dark"; }
    public void setThemePreference(String themePreference) { this.themePreference = themePreference; }
    public Long getTotalBytesDownloaded() { return totalBytesDownloaded != null ? totalBytesDownloaded : 0L; }
    public void setTotalBytesDownloaded(Long totalBytesDownloaded) { this.totalBytesDownloaded = totalBytesDownloaded; }
    public LocalDateTime getLastLoginAt() { return lastLoginAt; }
    public void setLastLoginAt(LocalDateTime lastLoginAt) { this.lastLoginAt = lastLoginAt; }
}
