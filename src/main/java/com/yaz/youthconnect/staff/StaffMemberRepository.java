package com.yaz.youthconnect.staff;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.yaz.youthconnect.users.User;

public interface StaffMemberRepository extends JpaRepository<StaffMember, Long>, JpaSpecificationExecutor<StaffMember> {

    @EntityGraph(attributePaths = {"permissions"})
    Optional<StaffMember> findByUser(User user);

    @EntityGraph(attributePaths = {"permissions"})
    Optional<StaffMember> findByUserId(Long userId);
}
