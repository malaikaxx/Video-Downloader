package com.streamvault;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final ContactMessageRepository contactMessageRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository,
                       ContactMessageRepository contactMessageRepository,
                       BCryptPasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.contactMessageRepository = contactMessageRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User registerUser(String username, String email, LocalDate birthdate, String phoneNumber, String rawPassword) {
        if (username == null || username.trim().length() < 3) {
            throw new IllegalArgumentException("Username must be at least 3 characters.");
        }
        if (rawPassword == null || rawPassword.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters.");
        }
        if (userRepository.existsByUsernameIgnoreCase(username.trim())) {
            throw new IllegalArgumentException("Username is already taken. Please choose another.");
        }
        if (userRepository.existsByEmailIgnoreCase(email.trim())) {
            throw new IllegalArgumentException("Email is already registered. Please sign in.");
        }

        User user = new User();
        user.setUsername(username.trim());
        user.setDisplayName(username.trim());
        user.setEmail(email.trim().toLowerCase());
        user.setBirthdate(birthdate);
        user.setPhoneNumber(phoneNumber.trim());
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(userRepository.count() == 0 || "admin".equalsIgnoreCase(username.trim()) ? "ADMIN" : "PRO_USER");
        user.setDefaultQuality("best_mp4");
        user.setThemePreference("dark");
        user.setTotalBytesDownloaded(0L);

        return userRepository.save(user);
    }

    public User authenticate(String loginId, String rawPassword) {
        Optional<User> userOpt = userRepository.findByUsernameIgnoreCaseOrEmailIgnoreCase(loginId.trim(), loginId.trim());
        if (userOpt.isEmpty()) {
            throw new IllegalArgumentException("Invalid Username/Email or Password.");
        }
        User user = userOpt.get();
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid Username/Email or Password.");
        }
        user.setLastLoginAt(LocalDateTime.now());
        return userRepository.save(user);
    }

    public Optional<User> findByUsername(String username) {
        return userRepository.findByUsernameIgnoreCaseOrEmailIgnoreCase(username, username);
    }

    public User updateProfile(String username,
                              String displayName,
                              String email,
                              String phoneNumber,
                              LocalDate birthdate,
                              String defaultQuality,
                              String themePreference) {
        User user = findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User account not found."));

        if (displayName != null && !displayName.isBlank()) {
            user.setDisplayName(displayName.trim());
        }
        if (email != null && !email.isBlank() && !email.trim().equalsIgnoreCase(user.getEmail())) {
            if (userRepository.existsByEmailIgnoreCase(email.trim())) {
                throw new IllegalArgumentException("That email address is already in use.");
            }
            user.setEmail(email.trim().toLowerCase());
        }
        if (phoneNumber != null && !phoneNumber.isBlank()) {
            user.setPhoneNumber(phoneNumber.trim());
        }
        if (birthdate != null) {
            user.setBirthdate(birthdate);
        }
        if (defaultQuality != null && !defaultQuality.isBlank()) {
            user.setDefaultQuality(defaultQuality.trim());
        }
        if (themePreference != null && (themePreference.equals("dark") || themePreference.equals("light"))) {
            user.setThemePreference(themePreference);
        }
        return userRepository.save(user);
    }

    public void changePassword(String username, String currentPassword, String newPassword) {
        User user = findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User account not found."));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("New password must be at least 6 characters.");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    public ContactMessage saveContactMessage(String fullName, String email, String subject, String message) {
        return saveContactMessage(fullName, email, subject, message, null, "NORMAL");
    }

    public ContactMessage saveContactMessage(String fullName,
                                             String email,
                                             String subject,
                                             String message,
                                             String username,
                                             String priority) {
        ContactMessage msg = new ContactMessage();
        msg.setFullName(fullName.trim());
        msg.setEmail(email.trim());
        msg.setSubject(subject.trim());
        msg.setMessage(message.trim());
        msg.setUsername(username);
        msg.setStatus("OPEN");
        msg.setPriority(priority != null && !priority.isBlank() ? priority.toUpperCase() : "NORMAL");
        msg.setTicketRef("SV-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        return contactMessageRepository.save(msg);
    }

    public List<ContactMessage> getTicketsForUser(String username, boolean isAdmin) {
        if (isAdmin) {
            return contactMessageRepository.findAllByOrderBySubmittedAtDesc();
        }
        return contactMessageRepository.findByUsernameIgnoreCaseOrderBySubmittedAtDesc(username);
    }

    public ContactMessage updateTicketStatus(Long id, String status) {
        ContactMessage msg = contactMessageRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Ticket not found."));
        msg.setStatus(status.toUpperCase());
        return contactMessageRepository.save(msg);
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }
}
