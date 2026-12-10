package vn.iotstar.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import vn.iotstar.mapper.UserMapper;
import vn.iotstar.repository.UserRepository;

@Controller
public class HomeController {
    private final UserRepository userRepository;
    private final UserMapper userMapper;

    public HomeController(UserRepository userRepository, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
    }

    @GetMapping({"/", "/dashboard"})
    public String home(Authentication authentication, Model model) {
        if (authentication != null && authentication.isAuthenticated()) {
            userRepository.findByEmailWithRole(authentication.getName())
                    .map(userMapper::toDto)
                    .ifPresent(userDTO -> model.addAttribute("currentUser", userDTO));
        }
        return "home";
    }

    @GetMapping("/access-denied")
    public String accessDenied() {
        return "access-denied";
    }
}
