package com.example.ticketero.repository;

import com.example.ticketero.model.entity.Advisor;
import com.example.ticketero.model.enums.AdvisorStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository para operaciones de acceso a datos de asesores.
 */
@Repository
public interface AdvisorRepository extends JpaRepository<Advisor, Long> {

    List<Advisor> findByStatus(AdvisorStatus status);

    @Query("SELECT a FROM Advisor a WHERE a.status = 'AVAILABLE' ORDER BY a.assignedTicketsCount ASC")
    List<Advisor> findAvailableAdvisorsOrderByAssignedTicketsCount();

    Optional<Advisor> findByEmail(String email);

    List<Advisor> findByModuleNumber(Integer moduleNumber);

    long countByStatus(AdvisorStatus status);

    @Query("SELECT a FROM Advisor a WHERE a.status = 'AVAILABLE' AND a.assignedTicketsCount = (SELECT MIN(a2.assignedTicketsCount) FROM Advisor a2 WHERE a2.status = 'AVAILABLE')")
    List<Advisor> findAdvisorsWithMinimumLoad();
}