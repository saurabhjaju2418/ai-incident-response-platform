package dev.saurabh.beacon.config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.*;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;
/**
 * Two auth modes:
 *  - default/demo profile: HTTP Basic with seeded users (admin/responder/viewer) so the
 *    one-command demo works with no external identity provider. Change passwords via env.
 *  - oidc profile: OAuth2 resource server validating JWTs from BEACON_OIDC_ISSUER;
 *    roles come from the "roles" claim (ADMIN / RESPONDER / VIEWER).
 * Alert webhooks may alternatively present X-Webhook-Token matching BEACON_WEBHOOK_TOKEN.
 * Phase 3 MCP (/mcp, Streamable HTTP): never unauthenticated. Same Basic/OIDC auth as
 * the API, or Authorization: Bearer <BEACON_MCP_TOKEN> which maps to a RESPONDER
 * service account ("mcp-service") that can read and propose but can never approve.
 */
@Configuration @EnableWebSecurity
public class SecurityConfig {
    @Value("${beacon.cors-allowed-origins:http://localhost:5173}") private String corsOrigins;
    @Value("${beacon.webhook-token:}") private String webhookToken;
    @Value("${beacon.mcp-token:}") private String mcpToken;

    @Bean PasswordEncoder passwordEncoder(){ return PasswordEncoderFactories.createDelegatingPasswordEncoder(); }

    @Bean @Profile("!oidc")
    UserDetailsService demoUsers(PasswordEncoder enc,
            @Value("${beacon.demo.admin-password:demo-admin}") String adminPw,
            @Value("${beacon.demo.responder-password:demo-responder}") String responderPw,
            @Value("${beacon.demo.viewer-password:demo-viewer}") String viewerPw){
        return new InMemoryUserDetailsManager(
            User.withUsername("admin").password(enc.encode(adminPw)).roles("ADMIN","RESPONDER","VIEWER").build(),
            User.withUsername("responder").password(enc.encode(responderPw)).roles("RESPONDER","VIEWER").build(),
            User.withUsername("viewer").password(enc.encode(viewerPw)).roles("VIEWER").build());
    }

    @Bean @Profile("!oidc")
    SecurityFilterChain demoChain(HttpSecurity http) throws Exception {
        return base(http).httpBasic(b -> {}).build();
    }
    @Bean @Profile("oidc")
    SecurityFilterChain oidcChain(HttpSecurity http) throws Exception {
        return base(http).oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(jwtRoles()))).build();
    }
    private HttpSecurity base(HttpSecurity http) throws Exception {
        return http
            .csrf(c -> c.disable())
            // Phase 4 hardening headers (API + Swagger UI; console is served by Netlify).
            .headers(h -> h
                .frameOptions(f -> f.deny())
                .contentTypeOptions(c -> {})
                .referrerPolicy(r -> r.policy(
                    org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                .permissionsPolicy(p -> p.policy("camera=(), microphone=(), geolocation=()")))
            .cors(c -> c.configurationSource(corsSource()))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .addFilterBefore(webhookFilter(), UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(mcpTokenFilter(), UsernamePasswordAuthenticationFilter.class)
            .authorizeHttpRequests(a -> a
                .requestMatchers("/actuator/health","/actuator/info","/swagger-ui/**","/swagger-ui.html","/v3/api-docs/**").permitAll()
                // Phase 4: full metrics scrape is ADMIN-only; health/info stay public.
                .requestMatchers("/actuator/prometheus","/actuator/metrics","/actuator/metrics/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST,"/api/v1/alerts","/api/alerts").hasAnyRole("RESPONDER","ADMIN","WEBHOOK")
                .requestMatchers(HttpMethod.POST,"/api/v1/proposals/*/review","/api/proposals/*/review").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH,"/api/v1/incidents/*/status","/api/incidents/*/status").hasAnyRole("RESPONDER","ADMIN")
                .requestMatchers(HttpMethod.POST,"/api/v1/incidents/*/proposals","/api/incidents/*/proposals").hasAnyRole("RESPONDER","ADMIN")
                .requestMatchers(HttpMethod.POST,"/api/v1/incidents/*/triage","/api/incidents/*/triage").hasAnyRole("RESPONDER","ADMIN")
                .requestMatchers(HttpMethod.GET,"/api/**").hasAnyRole("VIEWER","RESPONDER","ADMIN")
                .requestMatchers("/mcp","/mcp/**").hasAnyRole("VIEWER","RESPONDER","ADMIN")
                .anyRequest().authenticated());
    }
    private Filter webhookFilter(){
        return new GenericFilter(){
            public void doFilter(ServletRequest req,ServletResponse res,FilterChain chain) throws IOException,ServletException{
                HttpServletRequest r=(HttpServletRequest)req;
                if(!webhookToken.isBlank() && "POST".equals(r.getMethod()) && ("/api/v1/alerts".equals(r.getRequestURI()) || "/api/alerts".equals(r.getRequestURI()))
                        && webhookToken.equals(r.getHeader("X-Webhook-Token"))){
                    var auth=new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "webhook",null,List.of(new SimpleGrantedAuthority("ROLE_WEBHOOK")));
                    org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(auth);
                }
                chain.doFilter(req,res);
            }
        };
    }
    /** Bearer service token for MCP clients that cannot do Basic/OIDC. RESPONDER only:
        can read and create PENDING proposals, can never approve (ADMIN-only). */
    private Filter mcpTokenFilter(){
        return new GenericFilter(){
            public void doFilter(ServletRequest req,ServletResponse res,FilterChain chain) throws IOException,ServletException{
                HttpServletRequest r=(HttpServletRequest)req;
                String header=r.getHeader("Authorization");
                if(!mcpToken.isBlank() && r.getRequestURI().startsWith("/mcp")
                        && header!=null && header.equals("Bearer "+mcpToken)){
                    var auth=new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "mcp-service",null,List.of(new SimpleGrantedAuthority("ROLE_RESPONDER"),
                            new SimpleGrantedAuthority("ROLE_VIEWER")));
                    org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(auth);
                }
                chain.doFilter(req,res);
            }
        };
    }
    private Converter<Jwt,AbstractAuthenticationToken> jwtRoles(){
        return jwt -> {
            Collection<GrantedAuthority> authorities=new ArrayList<>();
            Object roles=jwt.getClaim("roles");
            if(roles instanceof Collection<?> c) c.forEach(r -> authorities.add(new SimpleGrantedAuthority("ROLE_"+r)));
            if(authorities.isEmpty()) authorities.add(new SimpleGrantedAuthority("ROLE_VIEWER"));
            return new JwtAuthenticationToken(jwt,authorities,jwt.getSubject());
        };
    }
    private CorsConfigurationSource corsSource(){
        CorsConfiguration cfg=new CorsConfiguration();
        // Known production frontends are always allowed; CORS_ALLOWED_ORIGINS adds more.
        // This keeps the Cloudflare Pages + Netlify consoles working even if the
        // Render env var still holds only an older origin.
        var origins=new LinkedHashSet<>(List.of(
            "https://beacon-ctm.pages.dev",
            "https://vaultfind.pages.dev",
            "https://beacon-incident-console.netlify.app",
            "http://localhost:5173","http://localhost:4173"));
        Arrays.stream(corsOrigins.split(",")).map(String::trim).filter(s->!s.isBlank()).forEach(origins::add);
        cfg.setAllowedOrigins(List.copyOf(origins));
        cfg.setAllowedMethods(List.of("GET","POST","PATCH","DELETE","OPTIONS"));
        cfg.setAllowedHeaders(List.of("Authorization","Content-Type","X-Webhook-Token","X-Correlation-Id",
            "Mcp-Session-Id","MCP-Protocol-Version","Last-Event-Id"));
        cfg.setExposedHeaders(List.of("Mcp-Session-Id","X-Correlation-Id"));
        cfg.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource src=new UrlBasedCorsConfigurationSource();
        src.registerCorsConfiguration("/**",cfg);
        return src;
    }
}
