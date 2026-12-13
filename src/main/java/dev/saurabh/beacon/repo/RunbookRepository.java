package dev.saurabh.beacon.repo;
import dev.saurabh.beacon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface RunbookRepository extends JpaRepository<Runbook,UUID>{ Optional<Runbook> findBySlug(String slug); }
