package dev.saurabh.beacon.repo;
import dev.saurabh.beacon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface TriageResultRepository extends JpaRepository<TriageResult,UUID>{ List<TriageResult> findByIncidentIdOrderByCreatedAtDesc(UUID incidentId); }
