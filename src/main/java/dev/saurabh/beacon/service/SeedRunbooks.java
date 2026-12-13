package dev.saurabh.beacon.service;
import java.util.List;
/** Original sample runbooks written for Beacon's demo corpus. */
final class SeedRunbooks {
    record Section(String name,String content) {}
    record Book(String slug,String title,String service,List<Section> sections) {}
    private SeedRunbooks() {}
    static final List<Book> ALL = List.of(
      new Book("checkout-latency","Checkout latency runbook","payments",List.of(
        new Section("Symptoms","Checkout p95 latency above 2 seconds, rising error budget burn, payment timeouts, slow order confirmation. Users see spinning checkout pages while downstream payment calls queue up."),
        new Section("Probable causes","Capacity saturation on checkout replicas, a slow downstream payment provider, database connection pool exhaustion, or a recent deploy that added a synchronous call in the checkout path."),
        new Section("First actions","Check replica CPU and request queue depth. Compare latency before and after the last deploy. Inspect database connection pool waiters. If capacity-bound, scale checkout replicas up; scaling is reversible. If a deploy correlates, prepare a rollback proposal for human approval."),
        new Section("Escalation","Escalate to payments on-call if p95 stays above 2 seconds for 15 minutes or payment success rate drops below 98 percent. Never restart payment workers during peak without approval."))),
      new Book("disk-full","Disk usage runbook","infra",List.of(
        new Section("Symptoms","Disk usage above 85 percent on a node, log volume growing fast, writes failing, services reporting no space left on device."),
        new Section("Probable causes","Unrotated application logs, a debug logging level left enabled, core dumps, or a runaway process writing temp files."),
        new Section("First actions","Identify the largest directories before deleting anything. Rotate and compress old logs. Check whether debug logging was recently enabled. Propose log rotation or volume expansion for human approval; do not delete unknown files."),
        new Section("Escalation","Escalate to infra on-call above 92 percent usage or if the database volume is affected. Database volumes must never be cleaned manually."))),
      new Book("tls-expiry","TLS certificate expiry runbook","edge",List.of(
        new Section("Symptoms","Certificate expires within 14 days, renewal automation failing, browsers warning about an expired or expiring certificate on the API domain."),
        new Section("Probable causes","ACME renewal challenge failing due to DNS change, expired credentials for the DNS provider, or a manually issued certificate with no automation."),
        new Section("First actions","Check the certificate expiry date and issuer. Verify DNS records for the challenge. Test renewal in staging first. Propose the renewal window for human approval before touching production edge config."),
        new Section("Escalation","Escalate to edge on-call if expiry is under 72 hours. An expired certificate breaks every client at once, so treat it as high severity."))),
      new Book("database-connections","Database connection pool runbook","database",List.of(
        new Section("Symptoms","Connection pool exhaustion, threads waiting for database connections, Hikari pool timeouts, queries queuing while database CPU stays low."),
        new Section("Probable causes","Connection leak after a deploy, long-running transactions holding connections, pool size too small for replica count, or a slow query blocking the pool."),
        new Section("First actions","Check active connections versus pool size per replica. Look for long-running transactions. Review recent deploys for unclosed sessions. Propose pool resize or leak fix for human approval; raising pool size without fixing a leak only delays exhaustion."),
        new Section("Escalation","Escalate to database on-call if waiters keep growing for 10 minutes or checkout is affected."))),
      new Book("error-rate-spike","Error rate spike runbook","platform",List.of(
        new Section("Symptoms","HTTP 5xx error rate spike, sudden increase in exceptions after a deploy, failing health checks, crash loops in a service."),
        new Section("Probable causes","Bad deploy, configuration change, expired secret or token, downstream dependency outage, or a schema migration mismatch."),
        new Section("First actions","Correlate the spike start with deploys and config changes. Read the top exception types. Check downstream dependency health. Propose rollback of the correlated deploy for human approval; rollback is usually faster than a forward fix."),
        new Section("Escalation","Escalate to the owning team if error rate exceeds 5 percent for 5 minutes. Page the incident commander above 20 percent."))),
      new Book("queue-backlog","Message queue backlog runbook","messaging",List.of(
        new Section("Symptoms","Queue depth growing, consumer lag increasing, delayed notifications or order updates, messages ageing beyond the processing SLO."),
        new Section("Probable causes","Consumer crash loop, a poison message blocking a partition, downstream slowness, or producer burst exceeding consumer capacity."),
        new Section("First actions","Check consumer health and restart count. Look for a single poison message retrying. Measure downstream latency. Propose scaling consumers or quarantining the poison message for human approval; never purge a queue without approval."),
        new Section("Escalation","Escalate to messaging on-call if lag threatens customer-facing freshness or the backlog grows for 30 minutes.")))
    );
}
