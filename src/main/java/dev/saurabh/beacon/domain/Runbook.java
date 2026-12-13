package dev.saurabh.beacon.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
/** A seeded operations runbook. Content is original sample material for the demo. */
@Entity @Table(name="runbooks")
public class Runbook {
    @Id private UUID id;
    @Column(nullable=false, unique=true, length=80) private String slug;
    @Column(nullable=false, length=180) private String title;
    @Column(nullable=false, length=80) private String service;
    @Column(name="created_at", nullable=false) private Instant createdAt;
    protected Runbook() {}
    public Runbook(String slug,String title,String service,Instant now){
        this.id=UUID.randomUUID(); this.slug=slug; this.title=title; this.service=service; this.createdAt=now;
    }
    public UUID getId(){return id;} public String getSlug(){return slug;}
    public String getTitle(){return title;} public String getService(){return service;}
}
