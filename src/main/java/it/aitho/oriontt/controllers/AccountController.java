package it.aitho.oriontt.controllers;

import it.aitho.oriontt.dto.AccountDTO;
import it.aitho.oriontt.dto.FitetCardUpdateDTO;
import it.aitho.oriontt.dto.RegisterRequestDTO;
import it.aitho.oriontt.dto.UpdateStatusRequestDTO;
import it.aitho.oriontt.entities.AccountStatus;
import it.aitho.oriontt.services.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {
    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    // POST API Register account (mandata da Ale su Teams)
    // POST /api/accounts → iscrizione: l'account resta PENDING finché non sceglie la password dal link
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)   // 201 invece di 200: è stata creata una risorsa nuova
    public AccountDTO register(@Valid @RequestBody RegisterRequestDTO request) {   // @RequestBody: JSON → DTO · @Valid: controlla i campi
        return accountService.register(request);   // il Controller non decide nulla: passa tutto al Service
    }

    // PATCH /api/accounts/5/status  con Body { "status": "APPROVED" } o { "status": "REJECTED" }
    // PATCH: modifico solo una parte (lo status) di una risorsa che esiste già
    @PatchMapping("/{id}/status")
    public AccountDTO updateStatus(@PathVariable Long id, @RequestBody UpdateStatusRequestDTO request) {
        return accountService.updateStatus(id, request.getStatus());   // tutta la logica nel Service
    }

    // GET /api/accounts?status=PENDING → lista per il pannello admin
    // @RequestParam: legge "status" dalla query string (dopo il ?)
    // required = false: se manca, status = null → tutti gli account
    // il testo "PENDING" viene convertito da Spring nell'enum AccountStatus (testo sbagliato → 400)
    @GetMapping
    public List<AccountDTO> getAccounts(@RequestParam(required = false) AccountStatus status) {
        return accountService.getAccounts(status);
    }

    // PATCH /api/accounts/me/fitet-card → il giocatore loggato modifica (o toglie) la SUA tessera
    @PatchMapping("/me/fitet-card")
    public AccountDTO updateMyFitetCard(@AuthenticationPrincipal Jwt jwt,
                                        @RequestBody FitetCardUpdateDTO request) {
        Long accountId = Long.valueOf(jwt.getSubject());
        return accountService.updateMyFitetCard(accountId, request.getFitetCardNumber());
    }
}
