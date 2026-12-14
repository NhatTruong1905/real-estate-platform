package com.ndnt.model.entity;

import com.ndnt.model.enums.AppointmentOrigin;
import com.ndnt.model.enums.AppointmentStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import java.time.Instant;

@Entity
@Table(name = "viewing_appointment", indexes = @Index(name = "ix_viewing_pair", columnList = "property_id,customer_id,scheduled_at"))
@Getter @Setter
public class ViewingAppointmentEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "property_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private PropertyEntity property;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "seller_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private UserEntity seller;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "customer_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private UserEntity customer;
    @OneToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "message_id", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private InteractionEntity message;
    @Column(name = "scheduled_at", nullable = false)
    private Instant scheduledAt;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10)
    private AppointmentOrigin origin;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16)
    private AppointmentStatus status;
    @Column(length = 1000)
    private String note;
}
