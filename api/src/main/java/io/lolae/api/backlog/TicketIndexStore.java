package io.lolae.api.backlog;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;
import java.util.UUID;

/**
 * Native-SQL store over {@code ticket_embeddings}: keeps the pgvector {@code vector} type out of the
 * Hibernate mapping while still powering embedding-based dedup (FR-5.1). Embeddings are produced by the
 * {@link io.lolae.api.ai.LanguageModel} port (D3); this class only persists and cosine-searches them.
 */
@Repository
public class TicketIndexStore {

    @PersistenceContext
    private EntityManager em;

    private final Clock clock;

    public TicketIndexStore(Clock clock) {
        this.clock = clock;
    }

    /** Records that {@code jiraKey} covers {@code featureLabel} for {@code prospectSlug}, with its embedding. */
    @Transactional
    public void insert(String jiraKey, String url, String featureLabel, String prospectSlug, float[] embedding) {
        Instant now = Instant.now(clock);
        Query query = em.createNativeQuery("""
                INSERT INTO ticket_embeddings
                    (id, jira_key, url, feature_label, prospect_slug, embedding, created_at, updated_at)
                VALUES (:id, :key, :url, :label, :slug, CAST(:vec AS vector), :now, :now)
                """);
        query.setParameter("id", UUID.randomUUID());
        query.setParameter("key", jiraKey);
        query.setParameter("url", url);
        query.setParameter("label", featureLabel);
        query.setParameter("slug", prospectSlug);
        query.setParameter("vec", toVectorLiteral(embedding));
        query.setParameter("now", now);
        query.executeUpdate();
    }

    /**
     * Nearest indexed tickets to {@code embedding} by cosine distance, closest first, keeping only those
     * within {@code maxDistance} (0 = identical, 2 = opposite). {@code limit} caps the shortlist.
     */
    @Transactional(readOnly = true)
    public List<Candidate> nearest(float[] embedding, int limit, double maxDistance) {
        Query query = em.createNativeQuery("""
                SELECT jira_key, url, feature_label, prospect_slug,
                       (embedding <=> CAST(:vec AS vector)) AS distance
                FROM ticket_embeddings
                WHERE (embedding <=> CAST(:vec AS vector)) <= :maxDistance
                ORDER BY distance ASC
                LIMIT :limit
                """);
        query.setParameter("vec", toVectorLiteral(embedding));
        query.setParameter("maxDistance", maxDistance);
        query.setParameter("limit", limit);

        List<Candidate> candidates = new ArrayList<>();
        for (Object row : query.getResultList()) {
            Object[] cols = (Object[]) row;
            candidates.add(new Candidate(
                    (String) cols[0],
                    (String) cols[1],
                    (String) cols[2],
                    (String) cols[3],
                    ((Number) cols[4]).doubleValue()));
        }
        return candidates;
    }

    /** Removes every indexed ticket. Used to reset dedup state between tests. */
    @Transactional
    public void deleteAll() {
        em.createNativeQuery("DELETE FROM ticket_embeddings").executeUpdate();
    }

    private String toVectorLiteral(float[] embedding) {
        StringJoiner joiner = new StringJoiner(",", "[", "]");
        for (float value : embedding) {
            joiner.add(Float.toString(value));
        }
        return joiner.toString();
    }

    /** A shortlisted dedup candidate: the ticket it points at plus its cosine distance to the query. */
    public record Candidate(String jiraKey, String url, String featureLabel, String prospectSlug, double distance) {
    }
}
