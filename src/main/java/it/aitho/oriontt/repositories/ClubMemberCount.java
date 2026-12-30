package it.aitho.oriontt.repositories;

// Una riga del conteggio: quale club e quanti membri
// Spring Data riempie i getter leggendo i nomi "as clubId" e "as members" della query
public interface ClubMemberCount {

    Long getClubId();

    long getMembers();
}
