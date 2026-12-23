package it.aitho.oriontt.dto;

import it.aitho.oriontt.entities.ClubRole;
import it.aitho.oriontt.entities.MembershipStatus;

// DTO di risposta: il club di chi è loggato, o la sua richiesta in attesa
public class MyClubDTO {

    private Long membershipId;
    private ClubDTO club;
    private ClubRole role;   // ADMIN = gestisce il club
    private MembershipStatus status;   // PENDING = l'admin deve ancora rispondere

    public MyClubDTO(Long membershipId, ClubDTO club, ClubRole role, MembershipStatus status) {
        this.membershipId = membershipId;
        this.club = club;
        this.role = role;
        this.status = status;
    }

    public Long getMembershipId() {
        return membershipId;
    }

    public ClubDTO getClub() {
        return club;
    }

    public ClubRole getRole() {
        return role;
    }

    public MembershipStatus getStatus() {
        return status;
    }
}
