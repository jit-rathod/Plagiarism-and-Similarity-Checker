package com.myteam.plagiarismchecker;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
/**
 * A registered user of the platform. Every saved check (CheckRecord) belongs to one AppUser.
 *
 * Named AppUser (not User) to avoid clashing with Spring Security's User class,
 * and mapped to the "users" table because USER is a reserved word in H2/MySQL.
 */
@Entity
@Table(name = "users")
public class AppUser 
{
    /** The two kinds of account. TEACHER needs an access code at registration. */
    public enum Role { USER, TEACHER }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, unique = true, length = 120)
    private String email;

    // BCrypt hash only - the raw password is never stored
    @Column(nullable = false)
    private String passwordHash;

    // Deliberately nullable in the database: accounts created before roles existed
    // have no value here, and getRole() treats them as normal users.
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Role role = Role.USER;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected AppUser() 
    {
        // required by JPA
    }

    public AppUser(String username, String email, String passwordHash) 
    {
        this(username, email, passwordHash, Role.USER);
    }

    public AppUser(String username, String email, String passwordHash, Role role) 
    {
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role == null ? Role.USER : role; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
