package com.pay_my_buddy.OC_P6.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.pay_my_buddy.OC_P6.model.Connection;

public interface ConnectionRepository extends JpaRepository<Connection, Connection.Id> {

    boolean existsByIdUserIdAndIdConnectionId(Long userId, Long connectionId);

    /** Relations d'un utilisateur, avec le compte de chaque relation chargé en une seule requête. */
    @Query("""
            SELECT c FROM Connection c JOIN FETCH c.friend
            WHERE c.owner.id = :userId
            ORDER BY LOWER(c.friend.username)
            """)
    List<Connection> findAllWithFriend(@Param("userId") Long userId);
}
