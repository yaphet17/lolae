package io.lolae.api.crm;

import io.lolae.api.crm.domain.CrmTaskDraft;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Port for a CRM (customer relationship management) system; the HubSpot adapter lives in
 * {@code integration/hubspot}. Vendor SDK/JSON types never cross this boundary — everything is a
 * neutral {@link CrmObject}. There is no {@code log} default adapter: when no CRM is connected the
 * resolver ({@link CrmProviders}) simply returns empty and the CRM step no-ops.
 */
public interface CrmProvider {

    /** Ensure the "Lolae Summary" property exists on both contacts and companies (idempotent). */
    void ensureSummaryProperties();

    Optional<CrmObject> findContactByEmail(String email);

    Optional<CrmObject> findCompanyByDomain(String domain);

    Optional<CrmObject> findCompanyByName(String name);

    List<CrmObject> contactsOfCompany(String companyId);

    /**
     * The configured lifecycle-stage options for the given object type, in funnel order. Drives both the
     * agent's choice of a valid target stage and the advance-only guard (never demote a record). Portals
     * customize these, so they are read from the CRM rather than assumed.
     */
    List<StageOption> lifecycleStages(CrmObjectType objectType);

    /** Write the given properties onto one CRM object. Only ever reached from the approval endpoint. */
    void updateObject(CrmObjectType objectType, String objectId, Map<String, String> properties);

    /** Create a task and associate it to the given CRM object. Only ever reached from the approval endpoint. */
    void createTask(CrmTaskDraft task, CrmObjectType associatedType, String associatedObjectId);

    enum CrmObjectType {
        CONTACT,
        COMPANY
    }

    /** One lifecycle-stage option: the internal {@code value} written back, a human {@code label}, and its
     * position in the funnel ({@code displayOrder}, ascending) so the sync can enforce advance-only. */
    record StageOption(String value, String label, int displayOrder) {
    }

    /** A resolved CRM record: its id, a human label for the review UI, and its current properties. */
    record CrmObject(CrmObjectType type, String id, String label, Map<String, String> properties) {

        public CrmObject {
            properties = properties == null ? Map.of() : Map.copyOf(properties);
        }

        public String property(String name) {
            return properties.get(name);
        }
    }
}
