package ru.mephi.personalspace.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "profile_versions",
        uniqueConstraints = @UniqueConstraint(columnNames = {"profile_id", "version_type"}))
public class ProfileVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profile_id", nullable = false)
    private Profile profile;

    @Enumerated(EnumType.STRING)
    @Column(name = "version_type", nullable = false, length = 20)
    private VersionType versionType = VersionType.DRAFT;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName = "";

    @Column(nullable = false, columnDefinition = "text")
    private String description = "";

    @Column(name = "avatar_data", columnDefinition = "text")
    private String avatarData;

    @Column(name = "cover_data", columnDefinition = "text")
    private String coverData;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Theme theme = Theme.MINIMAL;

    @Column(name = "accent_color", nullable = false, length = 7)
    private String accentColor = "#6366F1";

    public ProfileVersion() {}

    public Long getId() { return id; }

    public Profile getProfile() { return profile; }
    public void setProfile(Profile profile) { this.profile = profile; }

    public VersionType getVersionType() { return versionType; }
    public void setVersionType(VersionType versionType) { this.versionType = versionType; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getAvatarData() { return avatarData; }
    public void setAvatarData(String avatarData) { this.avatarData = avatarData; }

    public String getCoverData() { return coverData; }
    public void setCoverData(String coverData) { this.coverData = coverData; }

    public Theme getTheme() { return theme; }
    public void setTheme(Theme theme) { this.theme = theme; }

    public String getAccentColor() { return accentColor; }
    public void setAccentColor(String accentColor) { this.accentColor = accentColor; }
}
