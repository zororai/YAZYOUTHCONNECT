package com.yaz.youthconnect.users;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findFirstByEmail(String email);

    Optional<User> findFirstByPhoneNumber(String phoneNumber);

    boolean existsByEmail(String email);

    boolean existsByPhoneNumber(String phoneNumber);

    /** Regular (non-staff, non-superuser) app user, used by /auth/login/. */
    Optional<User> findFirstByEmailAndIsSuperuserFalseAndIsStaffFalse(String email);

    Optional<User> findFirstByPhoneNumberAndIsSuperuserFalseAndIsStaffFalse(String phoneNumber);
}
