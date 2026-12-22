package it.aitho.oriontt.dto;

// DTO di risposta: un club nell'elenco. Nessun dato dei membri
public class ClubDTO {

    private Long id;          // serve per dire in quale club si chiede di entrare
    private String name;
    private String city;
    private String address;   // può essere null

    // stesso ordine usato in ClubService.toDTO: id, name, city, address
    public ClubDTO(Long id, String name, String city, String address) {
        this.id = id;
        this.name = name;
        this.city = city;
        this.address = address;
    }

    // getter: Spring li usa per scrivere il JSON
    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getCity() {
        return city;
    }

    public String getAddress() {
        return address;
    }
}