package io.lolae.api.crm;

/**
 * The slice of CRM data the Backlog and Briefing agents may weave into a ticket or a Slack brief when a CRM
 * is connected. Deliberately tiny and vendor-neutral — no CRM object types cross into those agents.
 */
public record CrmContext(String companyName, String contactName, String jobTitle) {

    public boolean isEmpty() {
        return blank(companyName) && blank(contactName) && blank(jobTitle);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
