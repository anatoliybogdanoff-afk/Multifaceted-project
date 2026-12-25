package ru.mephi.personalspace.controller;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import ru.mephi.personalspace.service.PublicProfileService;

@Controller
public class PublicProfileController {
    private final PublicProfileService service;

    public PublicProfileController(PublicProfileService service) {
        this.service = service;
    }

    @GetMapping("/u/{username}")
    public String show(@PathVariable String username,
                       @RequestParam(required = false) Long tab,
                       Model model, HttpServletResponse response) {
        var result = service.findPublicProfile(username, tab);

        if (result.status() != PublicProfileService.Status.FOUND) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            model.addAttribute("message",
                    result.status() == PublicProfileService.Status.NOT_FOUND
                            ? "Профиль не найден" : "Профиль ещё не опубликован");
            return "error/profile-unavailable";
        }

        model.addAttribute("profile", result.profile());
        return "profile/public";
    }
}
