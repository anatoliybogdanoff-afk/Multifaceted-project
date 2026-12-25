package ru.mephi.personalspace.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import ru.mephi.personalspace.domain.*;
import ru.mephi.personalspace.repository.*;

import java.util.List;

@Service
public class PublicProfileService {
    private final UserRepository users;
    private final ProfileRepository profiles;
    private final ProfileVersionRepository versions;
    private final TabRepository tabs;
    private final ContentBlockRepository blocks;

    public PublicProfileService(UserRepository users, ProfileRepository profiles,
                                ProfileVersionRepository versions, TabRepository tabs,
                                ContentBlockRepository blocks) {
        this.users = users;
        this.profiles = profiles;
        this.versions = versions;
        this.tabs = tabs;
        this.blocks = blocks;
    }

    // DTO: only fields needed by the public HTML page.
    public record BlockView(String type, String title, String body,
                            String imageData, String linkUrl) {}
    public record TabView(Long id, String title) {}
    public record ProfileView(String username, String displayName, String description,
                              String avatarData, String coverData, String theme,
                              String accentColor, List<TabView> tabs,
                              Long selectedTabId, List<BlockView> blocks) {}
    public enum Status { FOUND, NOT_FOUND, NOT_PUBLISHED }
    public record Result(Status status, ProfileView profile) {}

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Result findPublicProfile(String username, Long tabId) {
        User user = users.findByUsername(username).orElse(null);
        if (user == null) {
            return new Result(Status.NOT_FOUND, null);
        }
        Profile profile = profiles.findByUser_Id(user.getId()).orElse(null);
        if (profile == null) {
            return new Result(Status.NOT_PUBLISHED, null);
        }
        ProfileVersion version = versions
                .findByProfile_IdAndVersionType(profile.getId(), VersionType.PUBLISHED)
                .orElse(null);
        if (version == null) {
            return new Result(Status.NOT_PUBLISHED, null);
        }

        return new Result(Status.FOUND, view(user, version, tabId));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ProfileView findPreview(String username, Long tabId) {
        User user = users.findByUsername(username).orElseThrow();
        Profile profile = profiles.findByUser_Id(user.getId()).orElseThrow();
        ProfileVersion version = versions.findByProfile_IdAndVersionType(
                profile.getId(), VersionType.DRAFT).orElseThrow();
        return view(user, version, tabId);
    }

    private ProfileView view(User user, ProfileVersion version, Long tabId) {
        List<Tab> visibleTabs = tabs
                .findByVersion_IdAndHiddenFalseOrderByPositionAscIdAsc(version.getId());
        Tab selected = visibleTabs.stream()
                .filter(tab -> tab.getId().equals(tabId))
                .findFirst().orElse(visibleTabs.isEmpty() ? null : visibleTabs.getFirst());

        List<BlockView> content = selected == null ? List.of() :
                blocks.findByTab_IdOrderByPositionAscIdAsc(selected.getId()).stream()
                        .map(block -> new BlockView(block.getBlockType().name(), block.getTitle(),
                                block.getBody(), block.getImageData(), block.getLinkUrl()))
                        .toList();

        return new ProfileView(
                user.getUsername(), version.getDisplayName(), version.getDescription(),
                version.getAvatarData(), version.getCoverData(), version.getTheme().name(),
                version.getAccentColor(),
                visibleTabs.stream().map(tab -> new TabView(tab.getId(), tab.getTitle())).toList(),
                selected == null ? null : selected.getId(), content);
    }
}
