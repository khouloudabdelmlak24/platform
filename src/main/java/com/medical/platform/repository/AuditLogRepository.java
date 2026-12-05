package com.medical.platform.repository;

import com.medical.platform.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("""
            SELECT a FROM AuditLog a LEFT JOIN a.user u
            WHERE (:action = '' OR a.action = :action)
              AND (:email = '' OR LOWER(u.email) LIKE LOWER(CONCAT('%', :email, '%')))
              AND a.timestamp >= :from
              AND a.timestamp < :to
            ORDER BY a.timestamp DESC
            """)
    Page<AuditLog> search(
            @Param("action") String action,
            @Param("email") String email,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable
    );

    @Query("SELECT DISTINCT a.action FROM AuditLog a ORDER BY a.action")
    List<String> findDistinctActions();
}