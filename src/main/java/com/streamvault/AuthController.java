package com.streamvault;

import jakarta.servlet.http.HttpSession;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/login")
    public String showLoginPage(HttpSession session) {
        if (session.getAttribute("loggedInUser") != null) {
            return "redirect:/";
        }
        return "login";
    }

    @PostMapping("/auth/login")
    public String loginUser(@RequestParam("loginId") String loginId,
                            @RequestParam("password") String password,
                            HttpSession session,
                            RedirectAttributes redirectAttributes) {
        try {
            User user = userService.authenticate(loginId, password);
            session.setAttribute("loggedInUser", user);
            return "redirect:/";
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
            return "redirect:/login";
        }
    }

    @GetMapping("/register")
    public String showRegisterPage(HttpSession session) {
        if (session.getAttribute("loggedInUser") != null) {
            return "redirect:/";
        }
        return "register";
    }

    @PostMapping("/auth/register")
    public String registerUser(@RequestParam("username") String username,
                               @RequestParam("email") String email,
                               @RequestParam("birthdate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate birthdate,
                               @RequestParam("phoneNumber") String phoneNumber,
                               @RequestParam("password") String password,
                               RedirectAttributes redirectAttributes) {
        try {
            userService.registerUser(username, email, birthdate, phoneNumber, password);
            redirectAttributes.addFlashAttribute("successMsg", "Workspace account created! Please sign in to launch StreamVault Studio.");
            return "redirect:/login";
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
            return "redirect:/register";
        }
    }

    @GetMapping("/contact")
    public String showContactPage() {
        return "contact";
    }

    @PostMapping("/auth/contact")
    public String submitContactUs(@RequestParam("fullName") String fullName,
                                  @RequestParam("email") String email,
                                  @RequestParam("subject") String subject,
                                  @RequestParam("message") String message,
                                  HttpSession session,
                                  RedirectAttributes redirectAttributes) {
        try {
            User current = (User) session.getAttribute("loggedInUser");
            ContactMessage saved = userService.saveContactMessage(
                    fullName, email, subject, message,
                    current != null ? current.getUsername() : null, "NORMAL"
            );
            redirectAttributes.addFlashAttribute("successMsg",
                    "Ticket " + saved.getTicketRef() + " created! Our engineering support team has logged your request.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMsg", "Could not submit ticket. Please verify all fields.");
        }
        return "redirect:/contact";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session, RedirectAttributes redirectAttributes) {
        session.invalidate();
        redirectAttributes.addFlashAttribute("successMsg", "You have signed out safely.");
        return "redirect:/login";
    }
}
