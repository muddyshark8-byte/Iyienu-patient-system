package com.iyienu.patientsystem;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LoginRedirectController {

    @GetMapping("/login")
    public String login(jakarta.servlet.http.HttpServletRequest request) {
        String q = request.getQueryString();
        return "redirect:/login.html" + (q == null ? "" : "?" + q);
    }
}