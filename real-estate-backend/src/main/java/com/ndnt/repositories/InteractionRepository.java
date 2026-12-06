package com.ndnt.repositories;

import com.ndnt.model.entity.InteractionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface InteractionRepository extends JpaRepository<InteractionEntity, Integer>, JpaSpecificationExecutor<InteractionEntity> {
    List<InteractionEntity> findByProperty_IdAndSender_Id(Integer propertyId, Integer senderId);

    List<InteractionEntity> findByReceiver_IdOrderByIdDesc(Integer receiverId);

    List<InteractionEntity> findByReceiver_IdAndStatusOrderByIdDesc(Integer receiverId, Integer status);

    List<InteractionEntity> findByProperty_IdAndSender_IdAndReceiver_IdAndInteractionType_Id(Integer propertyId, Integer senderId, Integer receiverId, Integer interactionTypeId);

    @Query("SELECT i FROM InteractionEntity i " +
            "JOIN FETCH i.property p " +
            "JOIN FETCH p.user owner " +
            "JOIN FETCH i.sender s " +
            "JOIN FETCH i.receiver r " +
            "JOIN FETCH i.interactionType t " +
            "WHERE owner.id = :sellerId OR r.id = :sellerId " +
            "ORDER BY i.id DESC")
    List<InteractionEntity> findDetailedSellerInteractions(@Param("sellerId") Integer sellerId);

    @Query("SELECT i FROM InteractionEntity i " +
            "JOIN FETCH i.property p " +
            "JOIN FETCH i.sender s " +
            "JOIN FETCH i.receiver r " +
            "JOIN FETCH i.interactionType t " +
            "WHERE (s.id = :userId OR r.id = :userId) AND UPPER(t.code) = 'MESSAGE' " +
            "ORDER BY i.id DESC")
    List<InteractionEntity> findDetailedChatMessagesByUser(@Param("userId") Integer userId);

    @Query("SELECT i FROM InteractionEntity i " +
            "JOIN FETCH i.property p " +
            "JOIN FETCH i.sender s " +
            "JOIN FETCH i.receiver r " +
            "JOIN FETCH i.interactionType t " +
            "WHERE p.id = :propertyId " +
            "AND ((s.id = :userId AND r.id = :partnerId) OR (s.id = :partnerId AND r.id = :userId)) " +
            "AND UPPER(t.code) = 'MESSAGE' " +
            "ORDER BY i.id ASC")
    List<InteractionEntity> findConversationMessages(@Param("propertyId") Integer propertyId,
                                                     @Param("userId") Integer userId,
                                                     @Param("partnerId") Integer partnerId);

    @Modifying
    @Transactional
    @Query("UPDATE InteractionEntity i SET i.status = 0 " +
            "WHERE i.property.id = :propertyId " +
            "AND i.sender.id = :senderId " +
            "AND i.receiver.id = :receiverId " +
            "AND i.interactionType.id IN :typeIds")
    void updateStatusToZeroForSpecificTypes(
            @Param("propertyId") Integer propertyId,
            @Param("senderId") Integer senderId,
            @Param("receiverId") Integer receiverId,
            @Param("typeIds") List<Integer> typeIds
    );

    @Query("SELECT QUARTER(i.createdDate) AS quarter, COUNT(i) AS count " +
            "FROM InteractionEntity i " +
            "WHERE YEAR(i.createdDate) = :year " +
            "GROUP BY QUARTER(i.createdDate) " +
            "ORDER BY QUARTER(i.createdDate)")
    List<Object[]> countInteractionsByQuarterInYear(@Param("year") int year);
}
