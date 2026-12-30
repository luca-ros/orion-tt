package it.aitho.oriontt.dto;

// DTO di risposta: un club nell'elenco di chi cerca dove iscriversi
// dei membri si vede solo QUANTI sono, mai i nomi
public class ClubListItemDTO {

    private Long id;          // serve per dire in quale club si chiede di entrare
    private String name;
    private String city;
    private String address;   // può essere null
    private long members;     // membri approvati, senza le richieste in attesa

    public ClubListItemDTO(Long id, String name, String city, String address, long members) {
        this.id = id;
        this.name = name;
        this.city = city;
        this.address = address;
        this.members = members;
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

    public long getMembers() {
        return members;
    }
}
