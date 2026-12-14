package com.ndnt.repositories;

import com.ndnt.model.entity.PropertyImageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PropertyImageRepository extends JpaRepository<PropertyImageEntity, Long> {
    List<PropertyImageEntity> findByProperty_IdInOrderByProperty_IdAscSortOrderAsc(Collection<Integer> propertyIds);

    boolean existsByUrl(String url);

    @Modifying(flushAutomatically = true)
    @Query("delete from PropertyImageEntity i where i.property.id = :propertyId")
    void deleteForProperty(@Param("propertyId") Integer propertyId);
}
