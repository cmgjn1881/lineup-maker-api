package com.lineupmaker.user.repository;

import com.lineupmaker.user.entity.UserIdentity;
import com.lineupmaker.user.entity.Users;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserIdentityRepository extends JpaRepository<UserIdentity, Long> {

    @Query("SELECT i FROM UserIdentity i JOIN FETCH i.user WHERE i.provider = :provider AND i.providerId = :providerId")
    Optional<UserIdentity> findWithUser(@Param("provider") String provider, @Param("providerId") String providerId);

    List<UserIdentity> findByUser_UserIdOrderByLinkedAtAscIdentityIdAsc(UUID userId);

    long countByUser_UserId(UUID userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE UserIdentity i SET i.user = :to WHERE i.user.userId = :fromUserId")
    int moveAll(@Param("fromUserId") UUID fromUserId, @Param("to") Users to);
}
