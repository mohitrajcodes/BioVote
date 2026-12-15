package com.biovote.dashboard.controller;

import com.biovote.common.exception.BioVoteException;
import com.biovote.security.dto.ChangePasswordRequest;
import com.biovote.security.service.AuthService;
import com.biovote.security.service.BioVoteUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/account")
public class AccountWebController {

    private final AuthService authService;

    public AccountWebController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/password")
    public String passwordForm(@AuthenticationPrincipal BioVoteUserPrincipal principal, Model model) {
        if (!model.containsAttribute("passwordForm")) {
            model.addAttribute("passwordForm", new ChangePasswordRequest("", "", ""));
        }
        model.addAttribute("accountEmail", principal.getUsername());
        model.addAttribute("accountRole", principal.getRole().name());
        return "auth/change-password";
    }

    @PostMapping("/password")
    public String updatePassword(
            @AuthenticationPrincipal BioVoteUserPrincipal principal,
            @Valid @ModelAttribute("passwordForm") ChangePasswordRequest request,
            BindingResult bindingResult,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("accountEmail", principal.getUsername());
            model.addAttribute("accountRole", principal.getRole().name());
            return "auth/change-password";
        }

        try {
            authService.changePassword(principal, request, httpRequest, httpResponse);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Your password has been updated securely.");
            return "redirect:/account/password";
        } catch (BioVoteException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("accountEmail", principal.getUsername());
            model.addAttribute("accountRole", principal.getRole().name());
            return "auth/change-password";
        }
    }
}
