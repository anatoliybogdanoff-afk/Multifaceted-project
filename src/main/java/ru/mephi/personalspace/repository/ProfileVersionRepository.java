package ru.mephi.personalspace.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mephi.personalspace.domain.ProfileVersion;
import ru.mephi.personalspace.domain.VersionType;
import java.util.Optional;

public interface ProfileVersionRepository extends JpaRepository<ProfileVersion, Long> {
    Optional<ProfileVersion> findByProfile_IdAndVersionType(Long profileId, VersionType versionType);
}
