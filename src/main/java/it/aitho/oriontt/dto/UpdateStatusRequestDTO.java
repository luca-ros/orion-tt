package it.aitho.oriontt.dto;

import it.aitho.oriontt.entities.AccountStatus;

// Body di PATCH /api/accounts/{id}/status → { "status": "APPROVED" } o { "status": "REJECTED" }
// tipo enum: se arriva un testo diverso (es. "BOH"), Spring risponde da solo 400
public class UpdateStatusRequestDTO {

    private AccountStatus status;

    public UpdateStatusRequestDTO() {      // costruttore vuoto: serve a Jackson per creare l'oggetto dal JSON
    }

    public AccountStatus getStatus() { return status; }
    public void setStatus(AccountStatus status) { this.status = status; }
}