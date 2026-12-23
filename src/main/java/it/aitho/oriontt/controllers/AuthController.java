package it.aitho.oriontt.controllers;

import it.aitho.oriontt.dto.PasswordLinkRequestDTO;
import it.aitho.oriontt.dto.SetPasswordRequestDTO;
import it.aitho.oriontt.services.PasswordService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import it.aitho.oriontt.dto.LoginRequestDTO;
import it.aitho.oriontt.dto.LoginResponseDTO;
import it.aitho.oriontt.services.AuthService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final PasswordService passwordService;

    public AuthController(AuthService authService, PasswordService passwordService) {
        this.authService = authService;
        this.passwordService = passwordService;
    }

    // POST /api/auth/login  con Body { "email": "...", "password": "..." }
    @PostMapping("/login")
    public LoginResponseDTO login(@RequestBody LoginRequestDTO request) {
        return authService.login(request);
    }

    // POST /api/auth/password-link con Body { "email": "..." } → manda il link per scegliere la password
    // risponde sempre 204, anche se l'email non esiste
    @PostMapping("/password-link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void requestPasswordLink(@Valid @RequestBody PasswordLinkRequestDTO request) {
        passwordService.requestLink(request.getEmail());
    }

    // POST /api/auth/password con Body { "token": "...", "password": "..." } → salva la password e fa il login
    @PostMapping("/password")
    public LoginResponseDTO setPassword(@Valid @RequestBody SetPasswordRequestDTO request) {
        return passwordService.setPassword(request.getToken(), request.getPassword());
    }
}