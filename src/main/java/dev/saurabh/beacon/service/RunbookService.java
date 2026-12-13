package dev.saurabh.beacon.service;
import dev.saurabh.beacon.domain.*;
import dev.saurabh.beacon.repo.*;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;
/**
 * Runbook corpus + retrieval (RAG source). Seeded sample runbooks are original
 * content written for this project. Retrieval ranks chunks by cosine similarity:
 * provider embeddings via Spring AI when OPENAI_API_KEY is set, otherwise the
 * deterministic local hashed-TF embedding stored at seed time. A keyword-overlap
 * boost is added in both modes. Every hit carries runbook + section for citation.
 */
@Service
public class RunbookService {
    public record Citation(String runbookTitle,String runbookSlug,String section,String excerpt,double score) {}
    private final RunbookRepository runbooks;
    private final RunbookChunkRepository chunks;
    private final ObjectProvider<EmbeddingModel> embeddingModel;
    private final boolean providerConfigured;
    public RunbookService(RunbookRepository runbooks,RunbookChunkRepository chunks,
                          ObjectProvider<EmbeddingModel> embeddingModel,
                          @Value("${OPENAI_API_KEY:}") String apiKey){
        this.runbooks=runbooks; this.chunks=chunks; this.embeddingModel=embeddingModel;
        this.providerConfigured = apiKey!=null && !apiKey.isBlank();
    }
    public boolean providerConfigured(){ return providerConfigured; }
    public String embeddingMode(){ return providerConfigured ? "spring-ai-provider-embedding" : LocalEmbeddings.MODEL; }

    @Transactional
    public void seedIfEmpty(){
        if(runbooks.count()>0) return;
        Instant now=Instant.now();
        for(var rb : SeedRunbooks.ALL){
            Runbook saved=runbooks.save(new Runbook(rb.slug(),rb.title(),rb.service(),now));
            for(var sec : rb.sections()){
                String text=rb.title()+" "+sec.name()+" "+sec.content();
                chunks.save(new RunbookChunk(saved,sec.name(),sec.content(),
                    LocalEmbeddings.toJson(LocalEmbeddings.embed(text)),LocalEmbeddings.MODEL));
            }
        }
    }
    @Transactional(readOnly=true)
    public List<Citation> search(String query,int limit){
        seedIfEmptyReadOnlyGuard();
        List<RunbookChunk> all=chunks.findAll();
        Set<String> qTokens=new HashSet<>(LocalEmbeddings.tokens(query));
        Map<UUID,Double> vectorScore=new HashMap<>();
        boolean providerUsed=false;
        if(providerConfigured && embeddingModel.getIfAvailable()!=null){
            try{
                EmbeddingModel model=embeddingModel.getObject();
                float[] q=model.embed(query);
                List<String> texts=all.stream().map(c->c.getRunbook().getTitle()+" "+c.getSection()+" "+c.getContent()).toList();
                List<float[]> vectors=model.embed(texts);
                for(int i=0;i<all.size();i++)
                    vectorScore.put(all.get(i).getId(),cosine(q,vectors.get(i)));
                providerUsed=true;
            }catch(Exception ignored){ vectorScore.clear(); }
        }
        if(!providerUsed){
            double[] q=LocalEmbeddings.embed(query);
            for(RunbookChunk c: all)
                vectorScore.put(c.getId(),LocalEmbeddings.cosine(q,LocalEmbeddings.fromJson(c.getEmbedding())));
        }
        return all.stream().map(c->{
            Set<String> cTokens=new HashSet<>(LocalEmbeddings.tokens(c.getRunbook().getTitle()+" "+c.getSection()+" "+c.getContent()));
            long overlap=qTokens.stream().filter(cTokens::contains).count();
            double keyword=qTokens.isEmpty()?0:(double)overlap/qTokens.size();
            double score=0.7*vectorScore.getOrDefault(c.getId(),0.0)+0.3*keyword;
            String excerpt=c.getContent().length()>280?c.getContent().substring(0,280)+"...":c.getContent();
            return new Citation(c.getRunbook().getTitle(),c.getRunbook().getSlug(),c.getSection(),excerpt,
                Math.round(score*1000.0)/1000.0);
        }).filter(c->c.score()>0.02)
          .sorted(Comparator.comparingDouble(Citation::score).reversed())
          .limit(Math.max(1,Math.min(limit,10))).toList();
    }
    private void seedIfEmptyReadOnlyGuard(){ /* seeding happens at startup; search stays read-only */ }
    private static double cosine(float[] a,float[] b){
        int n=Math.min(a.length,b.length); double dot=0,na=0,nb=0;
        for(int i=0;i<n;i++){ dot+=a[i]*b[i]; na+=a[i]*a[i]; nb+=b[i]*b[i]; }
        return (na==0||nb==0)?0:dot/(Math.sqrt(na)*Math.sqrt(nb));
    }
    @Transactional(readOnly=true)
    public List<Runbook> listRunbooks(){ return runbooks.findAll(); }
}
