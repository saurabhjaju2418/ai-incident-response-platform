package dev.saurabh.beacon.service;
import java.util.*;
/**
 * Deterministic local embedding used when no AI provider key is configured:
 * hashed term-frequency vector (256 dims) with stop-word removal. It is a real
 * vector retrieval signal, honestly labelled - it is not an LLM embedding.
 */
public final class LocalEmbeddings {
    public static final String MODEL = "local-hashed-tf-256";
    static final int DIMS = 256;
    private static final Set<String> STOP = Set.of("the","a","an","and","or","of","to","in","on","for","is","are",
        "with","at","by","from","this","that","it","as","be","if","then","than","into","over","under","per");
    private LocalEmbeddings() {}
    public static List<String> tokens(String text){
        List<String> out=new ArrayList<>();
        for(String t : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")){
            if(t.length()>2 && !STOP.contains(t)) out.add(stem(t));
        }
        return out;
    }
    private static String stem(String t){
        if(t.endsWith("ing") && t.length()>5) return t.substring(0,t.length()-3);
        if(t.endsWith("ed") && t.length()>4) return t.substring(0,t.length()-2);
        if(t.endsWith("es") && t.length()>4) return t.substring(0,t.length()-2);
        if(t.endsWith("s") && t.length()>3) return t.substring(0,t.length()-1);
        return t;
    }
    public static double[] embed(String text){
        double[] v=new double[DIMS];
        for(String t : tokens(text)) v[Math.floorMod(t.hashCode(),DIMS)] += 1.0;
        double norm=0; for(double x:v) norm+=x*x; norm=Math.sqrt(norm);
        if(norm>0) for(int i=0;i<DIMS;i++) v[i]/=norm;
        return v;
    }
    public static double cosine(double[] a,double[] b){
        int n=Math.min(a.length,b.length); double dot=0,na=0,nb=0;
        for(int i=0;i<n;i++){ dot+=a[i]*b[i]; na+=a[i]*a[i]; nb+=b[i]*b[i]; }
        if(na==0||nb==0) return 0;
        return dot/(Math.sqrt(na)*Math.sqrt(nb));
    }
    public static String toJson(double[] v){
        StringBuilder sb=new StringBuilder("[");
        for(int i=0;i<v.length;i++){ if(i>0) sb.append(','); sb.append(String.format(Locale.ROOT,"%.5f",v[i])); }
        return sb.append(']').toString();
    }
    public static double[] fromJson(String json){
        String body=json.replaceAll("[\\[\\]\\s]","");
        if(body.isBlank()) return new double[0];
        return Arrays.stream(body.split(",")).mapToDouble(Double::parseDouble).toArray();
    }
}
