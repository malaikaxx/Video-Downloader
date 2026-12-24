package com.streamvault;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "contact_messages")
public class ContactMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false, length = 120)
    private String email;

    @Column(nullable = false, length = 150)
    private String subject;

    @Column(nullable = false, length = 2000)
    private String message;

    @Column(nullable = false)
    private LocalDateTime submittedAt = LocalDateTime.now();

    @Column(length = 60)
    private String username;

    @Column(length = 30)
    private String status = "OPEN";

    @Column(length = 20)
    private String priority = "NORMAL";

    @Column(length = 30)
    private String ticketRef;

    public ContactMessage() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getStatus() { return status != null ? status : "OPEN"; }
    public void setStatus(String status) { this.status = status; }
    public String getPriority() { return priority != null ? priority : "NORMAL"; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getTicketRef() { return ticketRef != null ? ticketRef : ("SV-" + (id != null ? id : "NEW")); }
    public void setTicketRef(String ticketRef) { this.ticketRef = ticketRef; }
}
