package ru.mephi.personalspace.controller;

import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import ru.mephi.personalspace.service.PasswordResetService;
import ru.mephi.personalspace.service.BrevoEmailService;

@Controller
public class PasswordResetController {
    private static final Logger log = LoggerFactory.getLogger(PasswordResetController.class);
    private final PasswordResetService reset;

    public PasswordResetController(PasswordResetService reset) {
        this.reset = reset;
    }

    @GetMapping("/forgot-password")
    public String forgotPage() {
        return "forgot-password";
    }

    @PostMapping("/forgot-password")
    public String request(@RequestParam String email) {
        try {
            reset.request(email);
        } catch (BrevoEmailService.DeliveryException ex) {
            // Do not write the email address, reset URL or credentials to logs.
            log.warn("Password reset email could not be sent: {}", ex.getMessage());
        }
        return "redirect:/forgot-password?sent";
    }

    @GetMapping("/reset-password")
    public String resetPage(@RequestParam(defaultValue = "") String token,
                            Model model, HttpServletResponse response) {
        privatePage(response);
        model.addAttribute("token", token);
        model.addAttribute("valid", reset.isValid(token));
        return "reset-password";
    }

    @PostMapping("/reset-password")
    public String change(@RequestParam String token, @RequestParam String password,
                         @RequestParam String confirmation, Model model, HttpServletResponse response) {
        privatePage(response);
        try {
            reset.reset(token, password, confirmation);
        } catch (IllegalArgumentException ex) {
            model.addAttribute("error", ex.getMessage());
            model.addAttribute("token", token);
            model.addAttribute("valid", reset.isValid(token));
            return "reset-password";
        }
        return "redirect:/login?reset";
    }

    private void privatePage(HttpServletResponse response) {
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cache-Control", "no-store");
    }
}
