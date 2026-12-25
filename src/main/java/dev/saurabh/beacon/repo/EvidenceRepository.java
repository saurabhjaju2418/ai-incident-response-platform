package dev.saurabh.beacon.repo;
import dev.saurabh.beacon.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface EvidenceRepository extends JpaRepository<Evidence,UUID>{ List<Evidence> findByIncidentIdOrderByObservedAtAsc(UUID incidentId); long countByIncidentId(UUID incidentId); boolean existsByExternalId(String externalId);
    /** One grouped query for a whole page of incidents (fixes the list N+1). Rows: [incidentId, count]. */
    @Query("select e.incident.id, count(e) from Evidence e where e.incident.id in :ids group by e.incident.id")
    List<Object[]> countByIncidentIds(@Param("ids") Collection<UUID> ids); }
