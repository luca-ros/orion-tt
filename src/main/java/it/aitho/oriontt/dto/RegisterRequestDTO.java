package it.aitho.oriontt.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class RegisterRequestDTO {
    // controllati da @Valid nel Controller: se non validi → 400, prima di arrivare al Service
    @NotBlank
    @Email
    @Size(max = 255)                 // come la colonna nel DB
    private String email;            // obbligatoria, con formato valido

    @NotBlank
    @Size(max = 60)
    private String firstName;        // obbligatorio

    @NotBlank
    @Size(max = 60)
    private String lastName;         // obbligatorio

    private String fitetCardNumber;  // facoltativo: se non arriva nel JSON resta null

    public RegisterRequestDTO() {
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getFitetCardNumber() {
        return fitetCardNumber;
    }

    public void setFitetCardNumber(String fitetCardNumber) {
        this.fitetCardNumber = fitetCardNumber;
    }
}
