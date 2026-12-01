package com.aiworkassistant.user.repository;

import com.aiworkassistant.user.domain.User;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

    /** {@code normalizedEmail} phải là chữ thường; so sánh qua lower() để dùng index uk_users_email. */
    @Query("select u from User u where lower(u.email) = :normalizedEmail")
    Optional<User> findByNormalizedEmail(@Param("normalizedEmail") String normalizedEmail);

    @Query("select count(u) > 0 from User u where lower(u.email) = :normalizedEmail")
    boolean existsByNormalizedEmail(@Param("normalizedEmail") String normalizedEmail);
}
