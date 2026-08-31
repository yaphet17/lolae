package io.lolae.api.crm.domain;

/** How the CRM object behind a proposal was resolved — shown in the review UI so a bad match is caught. */
public enum MatchedBy {
    EMAIL,
    COMPANY_DOMAIN,
    COMPANY_NAME
}
