package io.lolae.api.crm;

import io.lolae.api.ai.AiProperties;
import io.lolae.api.ai.CannedLanguageModel;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.analysis.CallType;
import io.lolae.api.analysis.DealHealth;
import io.lolae.api.crm.CrmProvider.CrmObject;
import io.lolae.api.crm.CrmProvider.CrmObjectType;
import io.lolae.api.crm.domain.CrmChange;
import io.lolae.api.crm.domain.CrmChangeKind;
import io.lolae.api.crm.domain.CrmProposal;
import io.lolae.api.crm.domain.CrmProposalRepository;
import io.lolae.api.crm.domain.CrmProposalStatus;
import io.lolae.api.crm.domain.MatchedBy;
import io.lolae.api.prospect.domain.Contact;
import io.lolae.api.prospect.domain.Prospect;
import io.lolae.api.run.domain.Run;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CrmSyncServiceTest {

    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final UUID USER = UUID.randomUUID();

    private final FakeCrmProvider provider = new FakeCrmProvider();
    private final CrmProposalRepository repository = mock(CrmProposalRepository.class);
    private final CannedLanguageModel model = new CannedLanguageModel();
    private final CrmProperties properties = new CrmProperties("hubspot", "lolae_summary", "https://api.hubapi.com");
    private CrmSyncService service;

    @BeforeEach
    void setUp() {
        CrmProviders providers = accountId -> Optional.of(provider);
        CrmSummaryAgent summaryAgent = new CrmSummaryAgent(model, new AiProperties("canned", "gemini", Map.of()));
        service = new CrmSyncService(providers, repository, summaryAgent, properties);
        when(repository.save(any(CrmProposal.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repository.findByRunId(any())).thenReturn(Optional.empty());
    }

    @Test
    void proposesSummaryAddAndFieldFills_whenContactFoundByEmailHasNoSummary() {
        provider.contactByEmail = Optional.of(new CrmObject(CrmObjectType.CONTACT, "501", "Jane Doe",
                Map.of("email", "jane@acme.com")));
        Run run = meetRun(List.of("jane@acme.com"));
        Prospect prospect = new Prospect().setName("Acme")
                .setContacts(List.of(new Contact("Jane Doe", "VP Eng"))).setDomains(List.of());

        Optional<CrmProposal> proposal = service.propose(run, analysis("Great discovery call."), null, prospect,
                service.resolveTarget(run, prospect).orElseThrow());

        assertThat(proposal).isPresent();
        CrmProposal saved = proposal.get();
        assertThat(saved.getObjectType()).isEqualTo(CrmObjectType.CONTACT);
        assertThat(saved.getMatchedBy()).isEqualTo(MatchedBy.EMAIL);
        assertThat(kinds(saved)).contains(CrmChangeKind.SUMMARY_ADD, CrmChangeKind.FIELD_FILL);
        assertThat(change(saved, "jobtitle").proposedValue()).isEqualTo("VP Eng");
        assertThat(change(saved, "company").proposedValue()).isEqualTo("Acme");
        assertThat(change(saved, "lolae_summary").kind()).isEqualTo(CrmChangeKind.SUMMARY_ADD);
    }

    @Test
    void proposesSummaryUpdateViaAgent_whenContactAlreadyHasASummary() {
        provider.contactByEmail = Optional.of(new CrmObject(CrmObjectType.CONTACT, "501", "Jane Doe",
                Map.of("email", "jane@acme.com", "jobtitle", "VP Eng", "company", "Acme",
                        "lolae_summary", "Old summary")));
        model.enqueue(new CrmSummaryDraft("Merged summary with the latest call."));
        Run run = meetRun(List.of("jane@acme.com"));
        Prospect prospect = new Prospect().setName("Acme")
                .setContacts(List.of(new Contact("Jane Doe", "VP Eng"))).setDomains(List.of());

        CrmProposal saved = service.propose(run, analysis("Follow-up."), null, prospect,
                service.resolveTarget(run, prospect).orElseThrow()).orElseThrow();

        assertThat(saved.getChanges()).hasSize(1);
        CrmChange summary = saved.getChanges().get(0);
        assertThat(summary.kind()).isEqualTo(CrmChangeKind.SUMMARY_UPDATE);
        assertThat(summary.currentValue()).isEqualTo("Old summary");
        assertThat(summary.proposedValue()).isEqualTo("Merged summary with the latest call.");
    }

    @Test
    void resolvesByCompanyName_whenUploadHasNoEmailAndNoContactMatch() {
        provider.companyByName = Optional.of(new CrmObject(CrmObjectType.COMPANY, "9", "Acme",
                Map.of("name", "Acme")));
        Run run = uploadRun();
        Prospect prospect = new Prospect().setName("Acme").setContacts(List.of()).setDomains(List.of());

        CrmTarget target = service.resolveTarget(run, prospect).orElseThrow();
        assertThat(target.object().type()).isEqualTo(CrmObjectType.COMPANY);
        assertThat(target.matchedBy()).isEqualTo(MatchedBy.COMPANY_NAME);

        CrmProposal saved = service.propose(run, analysis("Intro call."), null, prospect, target).orElseThrow();
        assertThat(saved.getObjectType()).isEqualTo(CrmObjectType.COMPANY);
        assertThat(change(saved, "lolae_summary").kind()).isEqualTo(CrmChangeKind.SUMMARY_ADD);
    }

    @Test
    void providedAttendeeName_narrowsCompanyMatchToTheRightContact() {
        provider.companyByDomain = Optional.of(new CrmObject(CrmObjectType.COMPANY, "9", "Acme",
                Map.of("name", "Acme")));
        provider.companyContacts = List.of(
                new CrmObject(CrmObjectType.CONTACT, "700", "Sam Other", Map.of("email", "sam@acme.com")),
                new CrmObject(CrmObjectType.CONTACT, "701", "Jane Doe", Map.of("email", "jane@acme.com")));
        // The email did not resolve a contact directly and the Analyst named no contacts — only the uploaded
        // attendee name is available to pick the person out of the company.
        Run run = new Run().setAccountId(ACCOUNT).setCreatedByUserId(USER).setContactEmails(List.of())
                .setProvidedContacts(List.of(new io.lolae.api.run.domain.ProvidedContact("Jane Doe", "jane@acme.com")));
        Prospect prospect = new Prospect().setName("Acme").setContacts(List.of()).setDomains(List.of("acme.com"));

        CrmTarget target = service.resolveTarget(run, prospect).orElseThrow();

        assertThat(target.object().type()).isEqualTo(CrmObjectType.CONTACT);
        assertThat(target.object().id()).isEqualTo("701");
        assertThat(target.matchedBy()).isEqualTo(MatchedBy.COMPANY_DOMAIN);
    }

    @Test
    void secondProposalForSameRunIsSkipped() {
        when(repository.findByRunId(any())).thenReturn(Optional.of(new CrmProposal()));
        provider.contactByEmail = Optional.of(new CrmObject(CrmObjectType.CONTACT, "501", "Jane Doe", Map.of()));
        Run run = meetRun(List.of("jane@acme.com"));
        Prospect prospect = new Prospect().setName("Acme").setContacts(List.of()).setDomains(List.of());

        assertThat(service.propose(run, analysis("x"), null, prospect,
                service.resolveTarget(run, prospect).orElseThrow())).isEmpty();
    }

    @Test
    void applyWritesOnlySelectedChangesAndMarksApplied() {
        CrmProposal proposal = new CrmProposal()
                .setAccountId(ACCOUNT).setObjectType(CrmObjectType.CONTACT).setExternalObjectId("501")
                .setStatus(CrmProposalStatus.PROPOSED)
                .setChanges(List.of(
                        new CrmChange("lolae_summary", "lolae_summary", "Lolae Summary",
                                CrmChangeKind.SUMMARY_ADD, null, "New summary"),
                        new CrmChange("jobtitle", "jobtitle", "Job title",
                                CrmChangeKind.FIELD_FILL, null, "VP Eng")));
        UUID id = UUID.randomUUID();
        when(repository.findByIdAndAccountId(id, ACCOUNT)).thenReturn(Optional.of(proposal));

        CrmProposal applied = service.apply(id, List.of("lolae_summary"), ACCOUNT, USER);

        assertThat(provider.updatedId).isEqualTo("501");
        assertThat(provider.updated).containsExactly(Map.entry("lolae_summary", "New summary"));
        assertThat(applied.getStatus()).isEqualTo(CrmProposalStatus.APPLIED);
        assertThat(applied.getResolvedByUserId()).isEqualTo(USER);
    }

    @Test
    void rejectMarksRejectedWithoutWriting() {
        CrmProposal proposal = new CrmProposal().setAccountId(ACCOUNT).setStatus(CrmProposalStatus.PROPOSED);
        UUID id = UUID.randomUUID();
        when(repository.findByIdAndAccountId(id, ACCOUNT)).thenReturn(Optional.of(proposal));

        CrmProposal rejected = service.reject(id, ACCOUNT, USER);

        assertThat(rejected.getStatus()).isEqualTo(CrmProposalStatus.REJECTED);
        assertThat(provider.updated).isNull();
    }

    private Run meetRun(List<String> emails) {
        return new Run().setAccountId(ACCOUNT).setCreatedByUserId(USER).setContactEmails(emails);
    }

    private Run uploadRun() {
        return new Run().setAccountId(ACCOUNT).setCreatedByUserId(USER).setContactEmails(List.of());
    }

    private CallAnalysis analysis(String summary) {
        return new CallAnalysis("Acme", CallType.DISCOVERY, List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), DealHealth.STRONG, summary);
    }

    private List<CrmChangeKind> kinds(CrmProposal proposal) {
        return proposal.getChanges().stream().map(CrmChange::kind).toList();
    }

    private CrmChange change(CrmProposal proposal, String key) {
        return proposal.getChanges().stream().filter(c -> c.key().equals(key)).findFirst().orElseThrow();
    }

    private static final class FakeCrmProvider implements CrmProvider {
        private Optional<CrmObject> contactByEmail = Optional.empty();
        private Optional<CrmObject> companyByDomain = Optional.empty();
        private Optional<CrmObject> companyByName = Optional.empty();
        private List<CrmObject> companyContacts = List.of();
        private CrmObjectType updatedType;
        private String updatedId;
        private Map<String, String> updated;

        @Override
        public void ensureSummaryProperties() {
        }

        @Override
        public Optional<CrmObject> findContactByEmail(String email) {
            return contactByEmail;
        }

        @Override
        public Optional<CrmObject> findCompanyByDomain(String domain) {
            return companyByDomain;
        }

        @Override
        public Optional<CrmObject> findCompanyByName(String name) {
            return companyByName;
        }

        @Override
        public List<CrmObject> contactsOfCompany(String companyId) {
            return companyContacts;
        }

        @Override
        public void updateObject(CrmObjectType objectType, String objectId, Map<String, String> properties) {
            this.updatedType = objectType;
            this.updatedId = objectId;
            this.updated = properties;
        }
    }
}
