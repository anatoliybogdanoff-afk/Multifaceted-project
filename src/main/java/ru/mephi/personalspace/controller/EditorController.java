package ru.mephi.personalspace.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.mephi.personalspace.domain.BlockType;
import ru.mephi.personalspace.domain.Theme;
import ru.mephi.personalspace.service.EditorService;
import ru.mephi.personalspace.service.PublicProfileService;
import java.security.Principal;
import java.util.UUID;

@Controller
@RequestMapping("/editor")
public class EditorController {
    private final EditorService editor;
    private final PublicProfileService publicProfiles;

    public EditorController(EditorService editor, PublicProfileService publicProfiles) {
        this.editor = editor;
        this.publicProfiles = publicProfiles;
    }

    private String key(HttpSession session) {
        synchronized (session) {
            String key = (String) session.getAttribute("editingKey");
            if (key == null) {
                key = UUID.randomUUID().toString();
                session.setAttribute("editingKey", key);
            }
            return key;
        }
    }

    @GetMapping
    public String editor(Principal principal, HttpSession session, Model model) {
        model.addAttribute("draft", editor.findDraft(principal.getName(), key(session)));
        model.addAttribute("themes", Theme.values());
        model.addAttribute("types", BlockType.values());
        return "editor";
    }

    @PostMapping("/start")
    public String start(Principal p, HttpSession s, RedirectAttributes flash) {
        if (!editor.acquire(p.getName(), key(s))) {
            flash.addFlashAttribute("error", "Профиль редактируется на другом устройстве. Завершите там редактирование или подождите 90 секунд после закрытия редактора.");
        }
        return "redirect:/editor";
    }

    @PostMapping("/heartbeat")
    @ResponseBody
    public ResponseEntity<Void> heartbeat(Principal p, HttpSession s) {
        return editor.heartbeat(p.getName(), key(s)) ?
                ResponseEntity.noContent().build() : ResponseEntity.status(HttpStatus.CONFLICT).build();
    }

    @PostMapping("/stop")
    public String stop(Principal p, HttpSession s) {
        editor.release(p.getName(), key(s));
        return "redirect:/editor";
    }

    @PostMapping("/profile")
    @ResponseBody
    public ResponseEntity<String> save(Principal p, HttpSession s, @RequestParam String name,
                       @RequestParam String description, @RequestParam Theme theme,
                       @RequestParam String color, @RequestParam(required = false) MultipartFile avatar,
                       @RequestParam(required = false) MultipartFile cover,
                       @RequestParam(defaultValue = "false") boolean removeAvatar,
                       @RequestParam(defaultValue = "false") boolean removeCover) {
        return upload(() -> editor.saveProfile(p.getName(), key(s), name, description,
                theme, color, avatar, cover, removeAvatar, removeCover));
    }

    @PostMapping("/tabs")
    public String addTab(Principal p, HttpSession s, @RequestParam String title, RedirectAttributes flash) {
        return perform(flash, () -> editor.addTab(p.getName(), key(s), title));
    }

    @PostMapping("/tabs/{id}/save")
    public String saveTab(Principal p, HttpSession s, @PathVariable Long id,
                          @RequestParam String title, @RequestParam(defaultValue = "false") boolean hidden,
                          RedirectAttributes flash) {
        return perform(flash, () -> editor.updateTab(p.getName(), key(s), id, title, hidden));
    }

    @PostMapping("/tabs/{id}/delete")
    public String deleteTab(Principal p, HttpSession s, @PathVariable Long id, RedirectAttributes flash) {
        return perform(flash, () -> editor.removeTab(p.getName(), key(s), id));
    }

    @PostMapping("/tabs/{id}/move")
    public String moveTab(Principal p, HttpSession s, @PathVariable Long id,
                          @RequestParam int direction, RedirectAttributes flash) {
        return perform(flash, () -> editor.moveTab(p.getName(), key(s), id, direction));
    }

    @PostMapping("/tabs/{tabId}/blocks")
    public String addBlock(Principal p, HttpSession s, @PathVariable Long tabId,
                           @RequestParam BlockType type, RedirectAttributes flash) {
        return perform(flash, () -> editor.addBlock(p.getName(), key(s), tabId, type));
    }

    @PostMapping("/tabs/{tabId}/blocks/{blockId}/save")
    @ResponseBody
    public ResponseEntity<String> saveBlock(Principal p, HttpSession s, @PathVariable Long tabId,
                            @PathVariable Long blockId, @RequestParam String title,
                            @RequestParam(defaultValue = "") String body,
                            @RequestParam(defaultValue = "") String url,
                            @RequestParam(required = false) MultipartFile image,
                            @RequestParam(defaultValue = "false") boolean removeImage) {
        return upload(() -> editor.updateBlock(p.getName(), key(s), tabId, blockId,
                title, body, url, image, removeImage));
    }

    @PostMapping("/tabs/{tabId}/blocks/{blockId}/move")
    public String moveBlock(Principal p, HttpSession s, @PathVariable Long tabId,
                            @PathVariable Long blockId, @RequestParam int direction, RedirectAttributes flash) {
        return perform(flash, () -> editor.moveBlock(p.getName(), key(s), tabId, blockId, direction));
    }

    @PostMapping("/tabs/{tabId}/blocks/{blockId}/delete")
    public String deleteBlock(Principal p, HttpSession s, @PathVariable Long tabId,
                              @PathVariable Long blockId, RedirectAttributes flash) {
        return perform(flash, () -> editor.removeBlock(p.getName(), key(s), tabId, blockId));
    }

    @PostMapping("/publish")
    public String publish(Principal p, HttpSession s, RedirectAttributes flash) {
        return perform(flash, () -> editor.publish(p.getName(), key(s)));
    }

    @PostMapping("/unpublish")
    public String unpublish(Principal p, HttpSession s, RedirectAttributes flash) {
        return perform(flash, () -> editor.unpublish(p.getName(), key(s)));
    }

    @GetMapping("/preview")
    public String preview(Principal p, @RequestParam(required = false) Long tab, Model model) {
        model.addAttribute("profile", publicProfiles.findPreview(p.getName(), tab));
        model.addAttribute("preview", true);
        return "profile/public";
    }

    private String perform(RedirectAttributes flash, Runnable operation) {
        try {
            operation.run();
            flash.addFlashAttribute("message", "Изменения сохранены.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/editor";
    }

    private ResponseEntity<String> upload(Runnable operation) {
        try {
            operation.run();
            return ResponseEntity.ok("Изменения сохранены.");
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }
}
