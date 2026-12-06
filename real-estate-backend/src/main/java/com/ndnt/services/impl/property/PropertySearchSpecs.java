package com.ndnt.services.impl.property;

import com.ndnt.model.dto.request.PropertyRequestDTO;
import com.ndnt.model.entity.PropertyEntity;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public final class PropertySearchSpecs {
    private PropertySearchSpecs() {
    }

    public static Specification<PropertyEntity> byCriteria(PropertyRequestDTO searchDTO) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (searchDTO == null) {
                return builder.and(predicates.toArray(new Predicate[0]));
            }
            if (searchDTO.getTitle() != null && !searchDTO.getTitle().isBlank()) {
                predicates.add(builder.like(root.get("title"), "%" + searchDTO.getTitle().trim() + "%"));
            }
            if (searchDTO.getAddress() != null && !searchDTO.getAddress().isBlank()) {
                predicates.add(builder.like(root.get("address"), "%" + searchDTO.getAddress().trim() + "%"));
            }
            if (searchDTO.getDirection() != null && !searchDTO.getDirection().isBlank()) {
                predicates.add(builder.equal(root.get("direction"), searchDTO.getDirection().trim()));
            }
            if (searchDTO.getLegal() != null && !searchDTO.getLegal().isBlank()) {
                predicates.add(builder.equal(root.get("legal"), searchDTO.getLegal().trim()));
            }
            if (searchDTO.getArea() != null) {
                predicates.add(builder.equal(root.get("area"), searchDTO.getArea()));
            }
            if (searchDTO.getFloorCount() != null) {
                predicates.add(builder.equal(root.get("floorCount"), searchDTO.getFloorCount()));
            }
            if (searchDTO.getBedroomCount() != null) {
                predicates.add(builder.equal(root.get("bedroomCount"), searchDTO.getBedroomCount()));
            }
            if (searchDTO.getBathroomCount() != null) {
                predicates.add(builder.equal(root.get("bathroomCount"), searchDTO.getBathroomCount()));
            }
            if (searchDTO.getFromPrice() != null) {
                predicates.add(builder.greaterThanOrEqualTo(root.get("price"), searchDTO.getFromPrice()));
            }
            if (searchDTO.getToPrice() != null) {
                predicates.add(builder.lessThanOrEqualTo(root.get("price"), searchDTO.getToPrice()));
            }
            if (searchDTO.getWardId() != null) {
                predicates.add(builder.equal(root.join("ward").get("id"), searchDTO.getWardId()));
            }
            if (searchDTO.getDistrictId() != null) {
                predicates.add(builder.equal(root.join("ward").join("district").get("id"), searchDTO.getDistrictId()));
            }
            if (searchDTO.getStaffId() != null) {
                predicates.add(builder.equal(root.join("assignments").join("staff").get("id"), searchDTO.getStaffId()));
            }
            if (searchDTO.getCategoryId() != null) {
                predicates.add(builder.equal(root.join("category").get("id"), searchDTO.getCategoryId()));
            }
            if (searchDTO.getTypeId() != null) {
                predicates.add(builder.equal(root.join("type").get("id"), searchDTO.getTypeId()));
            }
            if (searchDTO.getStatus() != null && !searchDTO.getStatus().isBlank()) {
                predicates.add(builder.equal(root.get("status"), searchDTO.getStatus().trim()));
            }
            return builder.and(predicates.toArray(new Predicate[0]));
        };
    }
}
