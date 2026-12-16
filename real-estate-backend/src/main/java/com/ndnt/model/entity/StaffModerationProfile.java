package com.ndnt.model.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity @Table(name="staff_moderation_profile") @Getter @Setter
public class StaffModerationProfile {
    @Id private Integer id;
    @MapsId @OneToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id")
    private UserEntity user;
    @Column(nullable=false, unique=true) private String email;
    @Column(nullable=false) private boolean enabled;
    @Version private Long version;
}
