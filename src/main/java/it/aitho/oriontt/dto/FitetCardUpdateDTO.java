package it.aitho.oriontt.dto;


// null o vuoto = togli la tessera (lo gestisce AccountService)
public class FitetCardUpdateDTO {

    private String fitetCardNumber;

    public String getFitetCardNumber() {
        return fitetCardNumber;
    }

    public void setFitetCardNumber(String fitetCardNumber) {
        this.fitetCardNumber = fitetCardNumber;
    }
}