package dev.saurabh.beacon.domain;
import jakarta.persistence.*;
import java.util.UUID;
/**
 * One section of a runbook, embedded for retrieval.
 * The embedding is stored as a JSON array in a text column: a documented fallback
 * vector store that works on free-tier PostgreSQL without the pgvector extension.
 * Cosine similarity is computed in the application over this small corpus.
 */
@Entity @Table(name="runbook_chunks", indexes=@Index(name="idx_chunk_runbook", columnList="runbook_id"))
public class RunbookChunk {
    @Id private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="runbook_id", nullable=false) private Runbook runbook;
    @Column(nullable=false, length=180) private String section;
    @Column(nullable=false, length=4000) private String content;
    @Column(nullable=false, length=20000) private String embedding;
    @Column(name="embedding_model", nullable=false, length=80) private String embeddingModel;
    protected RunbookChunk() {}
    public RunbookChunk(Runbook runbook,String section,String content,String embedding,String embeddingModel){
        this.id=UUID.randomUUID(); this.runbook=runbook; this.section=section; this.content=content;
        this.embedding=embedding; this.embeddingModel=embeddingModel;
    }
    public UUID getId(){return id;} public Runbook getRunbook(){return runbook;}
    public String getSection(){return section;} public String getContent(){return content;}
    public String getEmbedding(){return embedding;} public String getEmbeddingModel(){return embeddingModel;}
}
