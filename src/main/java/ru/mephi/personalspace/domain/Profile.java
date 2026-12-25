package ru.mephi.personalspace.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "profiles")
public class Profile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "edit_session_id", length = 128)
    private String editSessionId;

    @Column(name = "edit_locked_until")
    private Instant editLockedUntil;

    public Profile() {}

    public Long getId() { return id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getEditSessionId() { return editSessionId; }
    public void setEditSessionId(String editSessionId) { this.editSessionId = editSessionId; }

    public Instant getEditLockedUntil() { return editLockedUntil; }
    public void setEditLockedUntil(Instant editLockedUntil) { this.editLockedUntil = editLockedUntil; }
}
