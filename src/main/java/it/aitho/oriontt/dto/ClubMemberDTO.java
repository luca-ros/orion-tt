package it.aitho.oriontt.dto;

import it.aitho.oriontt.entities.ClubRole;
import it.aitho.oriontt.entities.MembershipStatus;

import java.time.LocalDateTime;

// DTO di risposta: una persona del club, vista dall'admin
public class ClubMemberDTO {

    private Long membershipId;      // serve per approvare la richiesta
    private String firstName;
    private String lastName;
    private String email;
    private ClubRole role;
    private MembershipStatus status;
    private LocalDateTime createdAt;

    public ClubMemberDTO(Long membershipId, String firstName, String lastName, String email,
                         ClubRole role, MembershipStatus status, LocalDateTime createdAt) {
        this.membershipId = membershipId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.role = role;
        this.status = status;
        this.createdAt = createdAt;
    }

    public Long getMembershipId() {
        return membershipId;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getEmail() {
        return email;
    }

    public ClubRole getRole() {
        return role;
    }

    public MembershipStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}