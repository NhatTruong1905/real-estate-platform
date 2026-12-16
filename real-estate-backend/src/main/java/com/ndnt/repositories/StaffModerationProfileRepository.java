package com.ndnt.repositories;
import com.ndnt.model.entity.StaffModerationProfile;
import org.springframework.data.jpa.repository.JpaRepository;
public interface StaffModerationProfileRepository extends JpaRepository<StaffModerationProfile,Integer> {
    boolean existsByEmailAndIdNot(String email,Integer id);
}
