package dev.saurabh.beacon.repo;
import dev.saurabh.beacon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface AuditLogRepository extends JpaRepository<AuditLog,UUID>{ List<AuditLog> findByIncidentIdOrderByCreatedAtAsc(UUID incidentId); }
