package ru.mephi.personalspace.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import ru.mephi.personalspace.domain.*;
import ru.mephi.personalspace.repository.*;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ObjIntConsumer;

@Service
@Transactional
public class EditorService {
    private final UserRepository users;
    private final ProfileRepository profiles;
    private final ProfileVersionRepository versions;
    private final TabRepository tabs;
    private final ContentBlockRepository blocks;
    private final ImageService images;

    public EditorService(UserRepository users, ProfileRepository profiles,
                         ProfileVersionRepository versions, TabRepository tabs,
                         ContentBlockRepository blocks, ImageService images) {
        this.users = users;
        this.profiles = profiles;
        this.versions = versions;
        this.tabs = tabs;
        this.blocks = blocks;
        this.images = images;
    }

    public record BlockEdit(Long id, String type, String title, String body,
                            String imageData, String linkUrl) {}
    public record TabEdit(Long id, String title, boolean hidden, List<BlockEdit> blocks) {}
    public record EditorView(String username, String displayName, String description,
                             String avatarData, String coverData, String theme,
                             String accentColor, boolean published, boolean editable,
                             List<TabEdit> tabs) {}

    private Profile owner(String username, boolean lock) {
        var user = users.findByUsername(username).orElseThrow();
        return (lock ? profiles.lockByUserId(user.getId()) : profiles.findByUser_Id(user.getId()))
                .orElseThrow();
    }

    private boolean ownsLease(Profile profile, String key) {
        return key.equals(profile.getEditSessionId()) && profile.getEditLockedUntil() != null
                && profile.getEditLockedUntil().isAfter(Instant.now());
    }

    public boolean acquire(String username, String key) {
        Profile profile = owner(username, true);
        if (profile.getEditLockedUntil() != null
                && profile.getEditLockedUntil().isAfter(Instant.now())
                && !key.equals(profile.getEditSessionId())) return false;
        profile.setEditSessionId(key);
        profile.setEditLockedUntil(Instant.now().plusSeconds(90));
        return true;
    }

    public boolean heartbeat(String username, String key) {
        Profile profile = owner(username, true);
        if (!ownsLease(profile, key)) return false;
        profile.setEditLockedUntil(Instant.now().plusSeconds(90));
        return true;
    }

    public void release(String username, String key) {
        Profile profile = owner(username, true);
        if (key.equals(profile.getEditSessionId())) {
            profile.setEditSessionId(null);
            profile.setEditLockedUntil(null);
        }
    }

    private Profile writeOwner(String username, String key) {
        Profile profile = owner(username, true);
        if (!ownsLease(profile, key)) {
            throw new IllegalArgumentException("Сеанс редактирования недоступен. Начните редактирование заново.");
        }
        profile.setEditLockedUntil(Instant.now().plusSeconds(90));
        return profile;
    }

    private ProfileVersion draft(Profile profile) {
        return versions.findByProfile_IdAndVersionType(profile.getId(), VersionType.DRAFT).orElseThrow();
    }

    @Transactional(readOnly = true)
    public EditorView findDraft(String username, String key) {
        Profile profile = owner(username, false);
        ProfileVersion draft = draft(profile);
        List<TabEdit> result = tabs.findByVersion_IdOrderByPositionAscIdAsc(draft.getId()).stream()
                .map(tab -> new TabEdit(tab.getId(), tab.getTitle(), tab.getHidden(),
                        blocks.findByTab_IdOrderByPositionAscIdAsc(tab.getId()).stream()
                                .map(b -> new BlockEdit(b.getId(), b.getBlockType().name(), b.getTitle(),
                                        b.getBody(), b.getImageData(), b.getLinkUrl())).toList())).toList();
        return new EditorView(username, draft.getDisplayName(), draft.getDescription(),
                draft.getAvatarData(), draft.getCoverData(), draft.getTheme().name(),
                draft.getAccentColor(), versions.findByProfile_IdAndVersionType(
                profile.getId(), VersionType.PUBLISHED).isPresent(), ownsLease(profile, key), result);
    }

    private String limit(String value, int max, String label) {
        String text = value == null ? "" : value.strip();
        if (text.length() > max) throw new IllegalArgumentException(label + ": слишком длинное значение.");
        return text;
    }

    private String title(String value) {
        String result = limit(value, 100, "Название вкладки");
        if (result.isBlank()) throw new IllegalArgumentException("Введите название вкладки.");
        return result;
    }

    private String link(String value) {
        String result = limit(value, 2000, "Ссылка");
        if (result.isEmpty()) return null;
        try {
            URI uri = URI.create(result);
            if (uri.getHost() == null || !("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())))
                throw new IllegalArgumentException();
            return result;
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Введите полноценную ссылку http:// или https://.");
        }
    }

    public void saveProfile(String username, String key, String name, String description,
                            Theme theme, String color, MultipartFile avatar, MultipartFile cover,
                            boolean removeAvatar, boolean removeCover) {
        ProfileVersion draft = draft(writeOwner(username, key));
        if (!color.matches("#[0-9a-fA-F]{6}")) throw new IllegalArgumentException("Некорректный цвет.");
        draft.setDisplayName(limit(name, 100, "Имя"));
        draft.setDescription(limit(description, 10000, "Описание"));
        draft.setTheme(theme);
        draft.setAccentColor(color);
        draft.setAvatarData(images.updateImage(draft.getAvatarData(), avatar, removeAvatar));
        draft.setCoverData(images.updateImage(draft.getCoverData(), cover, removeCover));
    }

    private List<Tab> draftTabs(ProfileVersion draft) {
        return tabs.findByVersion_IdOrderByPositionAscIdAsc(draft.getId());
    }

    private Tab ownTab(ProfileVersion draft, Long id) {
        return draftTabs(draft).stream().filter(t -> t.getId().equals(id)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    private ContentBlock ownBlock(Tab tab, Long id) {
        return blocks.findByTab_IdOrderByPositionAscIdAsc(tab.getId()).stream()
                .filter(b -> b.getId().equals(id)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    public void addTab(String username, String key, String name) {
        ProfileVersion draft = draft(writeOwner(username, key));
        var list = draftTabs(draft);
        if (list.size() >= 30) throw new IllegalArgumentException("Максимум 30 вкладок.");
        Tab tab = new Tab();
        tab.setVersion(draft);
        tab.setTitle(title(name));
        tab.setPosition(list.stream().mapToInt(Tab::getPosition).max().orElse(-1) + 1);
        tabs.save(tab);
    }

    public void updateTab(String username, String key, Long id, String name, boolean hidden) {
        Tab tab = ownTab(draft(writeOwner(username, key)), id);
        tab.setTitle(title(name));
        tab.setHidden(hidden);
    }

    public void removeTab(String username, String key, Long id) {
        Tab tab = ownTab(draft(writeOwner(username, key)), id);
        tabs.delete(tab); // PostgreSQL ON DELETE CASCADE deletes its blocks.
    }

    private <T> void move(List<T> ordered, T item, int direction, ObjIntConsumer<T> setPosition) {
        if (direction != -1 && direction != 1) throw new IllegalArgumentException("Некорректное направление.");
        List<T> list = new ArrayList<>(ordered);
        int i = list.indexOf(item), next = i + direction;
        if (i < 0 || next < 0 || next >= list.size()) return;
        java.util.Collections.swap(list, i, next);
        for (int j = 0; j < list.size(); j++) setPosition.accept(list.get(j), j);
    }

    public void moveTab(String username, String key, Long id, int direction) {
        ProfileVersion draft = draft(writeOwner(username, key));
        move(draftTabs(draft), ownTab(draft, id), direction, Tab::setPosition);
    }

    public void addBlock(String username, String key, Long tabId, BlockType type) {
        Tab tab = ownTab(draft(writeOwner(username, key)), tabId);
        var list = blocks.findByTab_IdOrderByPositionAscIdAsc(tabId);
        if (list.size() >= 50) throw new IllegalArgumentException("Максимум 50 блоков во вкладке.");
        ContentBlock block = new ContentBlock();
        block.setTab(tab);
        block.setBlockType(type);
        block.setPosition(list.stream().mapToInt(ContentBlock::getPosition).max().orElse(-1) + 1);
        block.setTitle("");
        block.setBody("");
        blocks.save(block);
    }

    public void updateBlock(String username, String key, Long tabId, Long blockId, String name,
                            String body, String url, MultipartFile image, boolean removeImage) {
        Tab tab = ownTab(draft(writeOwner(username, key)), tabId);
        ContentBlock block = ownBlock(tab, blockId);
        block.setTitle(limit(name, 150, "Заголовок"));
        block.setBody(block.getBlockType() == BlockType.LINK ? "" : limit(body, 20000, "Текст"));
        boolean hasLink = block.getBlockType() == BlockType.LINK || block.getBlockType() == BlockType.CARD;
        boolean hasImage = block.getBlockType() == BlockType.IMAGE || block.getBlockType() == BlockType.CARD;
        block.setLinkUrl(hasLink ? link(url) : null);
        block.setImageData(hasImage ? images.updateImage(block.getImageData(), image, removeImage) : null);
    }

    public void moveBlock(String username, String key, Long tabId, Long blockId, int direction) {
        Tab tab = ownTab(draft(writeOwner(username, key)), tabId);
        move(blocks.findByTab_IdOrderByPositionAscIdAsc(tabId), ownBlock(tab, blockId),
                direction, ContentBlock::setPosition);
    }

    public void removeBlock(String username, String key, Long tabId, Long blockId) {
        Tab tab = ownTab(draft(writeOwner(username, key)), tabId);
        blocks.delete(ownBlock(tab, blockId));
    }

    public void publish(String username, String key) {
        Profile profile = writeOwner(username, key);
        ProfileVersion draft = draft(profile);
        if (draft.getDisplayName().isBlank()) throw new IllegalArgumentException("Перед публикацией укажите имя.");
        ProfileVersion published = versions.findByProfile_IdAndVersionType(profile.getId(), VersionType.PUBLISHED)
                .orElseGet(() -> {
                    ProfileVersion version = new ProfileVersion();
                    version.setProfile(profile);
                    version.setVersionType(VersionType.PUBLISHED);
                    return versions.save(version);
                });
        published.setDisplayName(draft.getDisplayName());
        published.setDescription(draft.getDescription());
        published.setAvatarData(draft.getAvatarData());
        published.setCoverData(draft.getCoverData());
        published.setTheme(draft.getTheme());
        published.setAccentColor(draft.getAccentColor());

        tabs.deleteAll(draftTabs(published));
        tabs.flush();
        for (Tab original : draftTabs(draft)) {
            Tab copy = new Tab();
            copy.setVersion(published);
            copy.setTitle(original.getTitle());
            copy.setPosition(original.getPosition());
            copy.setHidden(original.getHidden());
            tabs.save(copy);
            for (ContentBlock b : blocks.findByTab_IdOrderByPositionAscIdAsc(original.getId())) {
                ContentBlock clone = new ContentBlock();
                clone.setTab(copy);
                clone.setBlockType(b.getBlockType());
                clone.setPosition(b.getPosition());
                clone.setTitle(b.getTitle());
                clone.setBody(b.getBody());
                clone.setImageData(b.getImageData());
                clone.setLinkUrl(b.getLinkUrl());
                blocks.save(clone);
            }
        }
    }

    public void unpublish(String username, String key) {
        Profile profile = writeOwner(username, key);
        versions.findByProfile_IdAndVersionType(profile.getId(), VersionType.PUBLISHED)
                .ifPresent(versions::delete);
    }
}
