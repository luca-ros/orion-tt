package it.aitho.oriontt.dto;

import it.aitho.oriontt.entities.ClubRole;
import it.aitho.oriontt.entities.MembershipStatus;

// DTO di risposta: l'appartenenza a un club
public class ClubMembershipDTO {

    private Long id;                   // id della richiesta: servirà per approvarla
    private Long clubId;
    private String clubName;
    private ClubRole role;
    private MembershipStatus status;

    public ClubMembershipDTO(Long id, Long clubId, String clubName, ClubRole role, MembershipStatus status) {
        this.id = id;
        this.clubId = clubId;
        this.clubName = clubName;
        this.role = role;
        this.status = status;
    }



    public Long getId() {
        return id;
    }

    public Long getClubId() {
        return clubId;
    }

    public String getClubName() {
        return clubName;
    }

    public ClubRole getRole() {
        return role;
    }

    public MembershipStatus getStatus() {
        return status;
    }

}