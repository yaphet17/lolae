package io.lolae.api.crm;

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

    /** Write the given properties onto one CRM object. Only ever reached from the approval endpoint. */
    void updateObject(CrmObjectType objectType, String objectId, Map<String, String> properties);

    enum CrmObjectType {
        CONTACT,
        COMPANY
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
