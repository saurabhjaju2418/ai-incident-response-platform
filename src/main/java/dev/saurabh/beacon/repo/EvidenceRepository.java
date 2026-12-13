package dev.saurabh.beacon.repo;
import dev.saurabh.beacon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface EvidenceRepository extends JpaRepository<Evidence,UUID>{ List<Evidence> findByIncidentIdOrderByObservedAtAsc(UUID incidentId); long countByIncidentId(UUID incidentId); boolean existsByExternalId(String externalId); }
