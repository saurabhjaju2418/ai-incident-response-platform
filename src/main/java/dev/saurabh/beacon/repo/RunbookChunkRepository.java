package dev.saurabh.beacon.repo;
import dev.saurabh.beacon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface RunbookChunkRepository extends JpaRepository<RunbookChunk,UUID>{ List<RunbookChunk> findAllByOrderBySectionAsc(); }
