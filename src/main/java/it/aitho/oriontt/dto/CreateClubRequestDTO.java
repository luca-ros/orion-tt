package it.aitho.oriontt.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// DTO di richiesta per creare e modificare un club: solo quello che scrive l'utente
public class CreateClubRequestDTO {

    @NotBlank                 // null, vuoto o solo spazi → 400
    @Size(max = 80)
    private String name;

    @NotBlank
    @Size(max = 60)
    private String city;

    @Size(max = 150)
    private String address;   // facoltativo

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }
}