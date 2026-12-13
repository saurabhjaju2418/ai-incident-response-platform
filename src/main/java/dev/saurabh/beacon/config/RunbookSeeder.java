package dev.saurabh.beacon.config;
import dev.saurabh.beacon.service.RunbookService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
/** Seeds the sample runbook corpus on first run (all profiles; triage needs it). */
@Configuration
public class RunbookSeeder {
    @Bean @Order(1) CommandLineRunner seedRunbooks(RunbookService runbooks){
        return args -> runbooks.seedIfEmpty();
    }
}
