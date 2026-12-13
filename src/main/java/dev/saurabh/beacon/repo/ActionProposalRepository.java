package dev.saurabh.beacon.repo;
import dev.saurabh.beacon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface ActionProposalRepository extends JpaRepository<ActionProposal,UUID>{ List<ActionProposal> findByIncidentIdOrderByCreatedAtDesc(UUID incidentId); }
