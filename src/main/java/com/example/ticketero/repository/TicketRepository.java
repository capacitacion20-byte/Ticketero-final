package com.example.ticketero.repository;

import com.example.ticketero.model.entity.Ticket;
import com.example.ticketero.model.enums.QueueType;
import com.example.ticketero.model.enums.TicketStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository para operaciones de acceso a datos de tickets.
 */
@Repository
public interface TicketRepository extends JpaRepository<Ticket, Long> {

    Optional<Ticket> findByCodigoReferencia(UUID codigoReferencia);

    Optional<Ticket> findByNumero(String numero);

    @Query("SELECT t FROM Ticket t WHERE t.nationalId = :nationalId AND t.status IN :statuses")
    Optional<Ticket> findByNationalIdAndStatusIn(
        @Param("nationalId") String nationalId, 
        @Param("statuses") List<TicketStatus> statuses
    );

    @Query("SELECT t FROM Ticket t WHERE t.status = :status AND t.queueType = :queueType ORDER BY t.createdAt ASC")
    List<Ticket> findByStatusAndQueueTypeOrderByCreatedAtAsc(
        @Param("status") TicketStatus status,
        @Param("queueType") QueueType queueType
    );

    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.queueType = :queueType AND t.status IN :statuses AND t.createdAt < :createdAt")
    long countByQueueTypeAndStatusInAndCreatedAtBefore(
        @Param("queueType") QueueType queueType,
        @Param("statuses") List<TicketStatus> statuses,
        @Param("createdAt") java.time.LocalDateTime createdAt
    );

    List<Ticket> findByStatusOrderByCreatedAtAsc(TicketStatus status);

    long countByStatus(TicketStatus status);

    long countByQueueTypeAndStatus(QueueType queueType, TicketStatus status);
}