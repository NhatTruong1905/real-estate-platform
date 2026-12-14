package com.ndnt.model.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "property_image", uniqueConstraints = {
        @UniqueConstraint(name = "uk_property_image_key", columnNames = {"property_id", "object_key"}),
        @UniqueConstraint(name = "uk_property_image_order", columnNames = {"property_id", "sort_order"})
})
@Getter
@Setter
public class PropertyImageEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private PropertyEntity property;

    @Column(name = "object_key", nullable = false, length = 255)
    private String objectKey;

    @Column(name = "url", nullable = false, length = 255)
    private String url;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
