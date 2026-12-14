package com.ndnt.repositories;

import com.ndnt.model.entity.ViewingAppointmentEntity;
import com.ndnt.model.enums.AppointmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.*;

public interface ViewingAppointmentRepository extends JpaRepository<ViewingAppointmentEntity, Long> {
    boolean existsByMessage_Id(Integer messageId);
    @Query("select a.property.id from ViewingAppointmentEntity a where a.id = :id")
    Optional<Integer> propertyIdForAppointment(@Param("id") Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from ViewingAppointmentEntity a where a.id = :id")
    Optional<ViewingAppointmentEntity> findLockedById(@Param("id") Long id);

    List<ViewingAppointmentEntity> findByProperty_IdAndCustomer_IdOrderByScheduledAtDesc(Integer propertyId, Integer customerId);
    List<ViewingAppointmentEntity> findByMessage_IdIn(Collection<Integer> ids);
    boolean existsByProperty_IdAndCustomer_IdAndScheduledAtAndStatusIn(Integer propertyId, Integer customerId,
                                                                    Instant scheduledAt, Collection<AppointmentStatus> statuses);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from ViewingAppointmentEntity a where a.property.id = :propertyId and a.customer.id = :customerId order by a.id")
    List<ViewingAppointmentEntity> lockForCustomer(@Param("propertyId") Integer propertyId, @Param("customerId") Integer customerId);
}
