package dev.saurabh.beacon.repo;
import dev.saurabh.beacon.domain.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface IncidentRepository extends JpaRepository<Incident,UUID>{ Optional<Incident> findByFingerprint(String fingerprint); Page<Incident> findAllByOrderByOpenedAtDesc(Pageable pageable); }
