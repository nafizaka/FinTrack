package com.fintrack.fintrack.controller;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.fintrack.fintrack.dto.ProfileForm;
import com.fintrack.fintrack.model.User;
import com.fintrack.fintrack.repository.UserRepository;
import com.fintrack.fintrack.service.UserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@Controller
public class ProfileController {

    private final UserRepository userRepository;
    private final UserService userService;

    public ProfileController(
            UserRepository userRepository,
            UserService userService) {
        this.userRepository = userRepository;
        this.userService = userService;
    }

    private User getLoggedInUser(UserDetails userDetails) {
        return userRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(()
                        -> new RuntimeException("Pengguna tidak ditemukan"));
    }

    @GetMapping("/profile")
    public String profile(
            @org.springframework.security.core.annotation.AuthenticationPrincipal UserDetails userDetails,
            Model model) {

        User user = getLoggedInUser(userDetails);

        ProfileForm form = new ProfileForm();
        form.setName(user.getName());
        form.setEmail(user.getEmail());

        model.addAttribute("user", user);
        model.addAttribute("form", form);

        return "profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(
            @Valid @ModelAttribute("form") ProfileForm form,
            BindingResult result,
            @org.springframework.security.core.annotation.AuthenticationPrincipal UserDetails userDetails,
            Model model,
            RedirectAttributes redirectAttributes,
            HttpServletRequest request,
            HttpServletResponse response) {

        User currentUser = getLoggedInUser(userDetails);

        if (result.hasErrors()) {
            model.addAttribute("user", currentUser);
            return "profile";
        }

        try {
            User updatedUser = userService.updateProfile(
                    currentUser.getUserId(),
                    form.getName(),
                    form.getEmail()
            );

            Authentication currentAuth
                    = SecurityContextHolder.getContext().getAuthentication();

            UserDetails updatedPrincipal
                    = org.springframework.security.core.userdetails.User
                            .withUsername(updatedUser.getEmail())
                            .password(updatedUser.getPassword())
                            .authorities(currentAuth.getAuthorities())
                            .build();

            Authentication newAuth
                    = new UsernamePasswordAuthenticationToken(
                            updatedPrincipal,
                            currentAuth.getCredentials(),
                            currentAuth.getAuthorities()
                    );

            SecurityContext context
                    = SecurityContextHolder.createEmptyContext();

            context.setAuthentication(newAuth);
            SecurityContextHolder.setContext(context);

            new HttpSessionSecurityContextRepository()
                    .saveContext(context, request, response);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Profil berhasil diperbarui."
            );

            return "redirect:/profile";

        } catch (IllegalArgumentException e) {
            result.rejectValue("email", "duplicate", e.getMessage());
            model.addAttribute("user", currentUser);
            return "profile";
        }
    }
}
