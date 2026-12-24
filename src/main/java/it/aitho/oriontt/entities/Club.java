package it.aitho.oriontt.entities;

import jakarta.persistence.*;

// Entity: Hibernate crea la tabella "clubs" partendo da questa class
@Entity
@Table(name = "clubs")
public class Club {

    // PK: generata dal database (AUTO_INCREMENT)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // nome mostrato nell'elenco dei club: obbligatorio
    @Column(name = "name", nullable = false)
    private String name;

    // città: obbligatoria, distingue due club con un nome simile
    @Column(name = "city", nullable = false)
    private String city;

    // indirizzo della palestra: facoltativo
    @Column(name = "address")
    private String address;

    // nome e città puliti (vedi ClubName): UNIQUE, così due club uguali non entrano neanche nello stesso istante
    // può essere null solo nei club creati prima di questa colonna: li riempie ClubNameKeyInitializer
    @Column(name = "name_key", unique = true, length = 160)
    private String nameKey;

    // costruttore vuoto: serve a JPA per creare l'oggetto quando legge una riga
    public Club() {
    }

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

    public String getNameKey() {
        return nameKey;
    }

    public void setNameKey(String nameKey) {
        this.nameKey = nameKey;
    }

    public Long getId() {
        return id;
    }
}