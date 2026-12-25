package ru.mephi.personalspace.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "tabs")
public class Tab {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false)
    private ProfileVersion version;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private boolean hidden;

    public Tab() {}

    public Long getId() { return id; }

    public ProfileVersion getVersion() { return version; }
    public void setVersion(ProfileVersion version) { this.version = version; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }

    public boolean getHidden() { return hidden; }
    public void setHidden(boolean hidden) { this.hidden = hidden; }
}
