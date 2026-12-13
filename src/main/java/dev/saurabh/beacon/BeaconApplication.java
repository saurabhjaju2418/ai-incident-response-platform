package dev.saurabh.beacon;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import java.net.URI;
@SpringBootApplication
public class BeaconApplication {
    public static void main(String[] args) {
        normalizeDatabaseUrl();
        SpringApplication.run(BeaconApplication.class, args);
    }
    /** Render/Heroku-style DATABASE_URL is postgres://user:pass@host:port/db; JDBC needs jdbc:postgresql://... */
    static void normalizeDatabaseUrl() {
        String url = System.getenv("DATABASE_URL");
        if (url == null || !(url.startsWith("postgres://") || url.startsWith("postgresql://"))) return;
        URI uri = URI.create(url);
        int port = uri.getPort() == -1 ? 5432 : uri.getPort();
        String jdbc = "jdbc:postgresql://" + uri.getHost() + ":" + port + uri.getPath()
            + (uri.getQuery() == null ? "" : "?" + uri.getQuery());
        System.setProperty("spring.datasource.url", jdbc);
        if (uri.getUserInfo() != null) {
            String[] parts = uri.getUserInfo().split(":", 2);
            System.setProperty("spring.datasource.username", parts[0]);
            if (parts.length > 1) System.setProperty("spring.datasource.password", parts[1]);
        }
    }
}
