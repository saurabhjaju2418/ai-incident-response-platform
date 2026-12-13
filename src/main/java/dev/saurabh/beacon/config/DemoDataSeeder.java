package dev.saurabh.beacon.config;
import dev.saurabh.beacon.api.Dtos.AlertRequest;
import dev.saurabh.beacon.domain.Severity;
import dev.saurabh.beacon.repo.IncidentRepository;
import dev.saurabh.beacon.service.IncidentService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
/** Seeds clearly-labelled demo incidents on first run (profile "demo", on by default
    via spring.profiles.default). Disable with SPRING_PROFILES_ACTIVE=prod. */
@Configuration @Profile("demo")
public class DemoDataSeeder {
    @Bean CommandLineRunner seed(IncidentRepository incidents,IncidentService service){
        return args -> {
            if(incidents.count()>0) return;
            Instant now=Instant.now();
            var a=service.ingest(new AlertRequest("Checkout latency elevated","payments",
                "Demo data: p95 checkout latency reached 2.4s in eu-west.",Severity.HIGH,now.minus(42,ChronoUnit.MINUTES),"demo-1"),"demo-seeder");
            service.ingest(new AlertRequest("Checkout latency elevated","payments",
                "Demo data: p95 still above 2s, error budget burning.",Severity.CRITICAL,now.minus(18,ChronoUnit.MINUTES),"demo-2"),"demo-seeder");
            service.propose(a.id(),new dev.saurabh.beacon.api.Dtos.ProposalRequest(
                "Scale checkout service to 6 replicas","Demo proposal: latency is capacity-bound; scaling is reversible."),"responder");
            service.ingest(new AlertRequest("Disk usage above 85%","infra",
                "Demo data: log volume on node-7 at 87%.",Severity.MEDIUM,now.minus(3,ChronoUnit.HOURS),"demo-3"),"demo-seeder");
            service.ingest(new AlertRequest("TLS certificate expires in 6 days","edge",
                "Demo data: api.example.com certificate renewal pending.",Severity.LOW,now.minus(1,ChronoUnit.DAYS),"demo-4"),"demo-seeder");
        };
    }
}
