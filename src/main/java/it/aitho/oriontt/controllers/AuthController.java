package it.aitho.oriontt.controllers;

import it.aitho.oriontt.dto.LoginRequestDTO;
import it.aitho.oriontt.dto.LoginResponseDTO;
import it.aitho.oriontt.services.AuthService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // POST /api/auth/login  con Body { "email": "...", "password": "..." }
    @PostMapping("/login")
    public LoginResponseDTO login(@RequestBody LoginRequestDTO request) {
        return authService.login(request);
    }
}