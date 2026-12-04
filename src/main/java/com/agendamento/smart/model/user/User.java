package com.agendamento.smart.model.user;

import com.agendamento.smart.model.clinic.Clinic;
import com.agendamento.smart.model.unit.ClinicUnit;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name="USERS")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class User implements UserDetails {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private String login;
    private String password;
    @Enumerated(EnumType.STRING)
    private UserRole role;

    @Builder.Default
    @Column(nullable = false)
    private boolean active = true;

//    @ManyToOne(fetch = FetchType.LAZY)
    @JsonManagedReference
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "clinic_id")
    private Clinic clinic;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "clinic_unit_id")
    private ClinicUnit clinicUnit;

    @PrePersist
    @PreUpdate
    private void validateClinicUnit() {
        if (role == UserRole.SUPER_ADMIN_GLOBAL) {
            if (clinic != null || clinicUnit != null) {
                throw new IllegalStateException("O administrador global não pode possuir clínica ou unidade");
            }
            return;
        }
        if (clinic == null || clinicUnit == null) {
            throw new IllegalStateException("Usuários de clínica devem possuir clínica e unidade");
        }
        if (clinic != null && clinicUnit != null
                && !clinic.getId().equals(clinicUnit.getClinic().getId())) {
            throw new IllegalStateException("A unidade do usuário deve pertencer à sua clínica");
        }
    }

    @JsonIgnore
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        if (this.role == UserRole.SUPER_ADMIN_GLOBAL) {
            return List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN_GLOBAL"));
        }
        if(this.role == UserRole.ADMIN) return List.of(new SimpleGrantedAuthority("ROLE_ADMIN"), new SimpleGrantedAuthority("ROLE_USER"));
        else return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Override
    public String getUsername() {
        return login;
    }

    @JsonIgnore
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @JsonIgnore
    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @JsonIgnore
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @JsonIgnore
    @Override
    public boolean isEnabled() {
        return active;
    }
}
