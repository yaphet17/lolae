package io.lolae.api.prospect;

import io.lolae.api.TestcontainersConfiguration;
import io.lolae.api.analysis.ObjectionType;
import io.lolae.api.analysis.Party;
import io.lolae.api.prospect.domain.Commitment;
import io.lolae.api.prospect.domain.CommitmentRepository;
import io.lolae.api.prospect.domain.CommitmentStatus;
import io.lolae.api.prospect.domain.Objection;
import io.lolae.api.prospect.domain.ObjectionRepository;
import io.lolae.api.prospect.domain.ObjectionStatus;
import io.lolae.api.prospect.domain.Prospect;
import io.lolae.api.prospect.service.ProspectService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class PrepCandidateScopeTest {

    @Autowired
    private ProspectService prospectService;

    @Autowired
    private ObjectionRepository objections;

    @Autowired
    private CommitmentRepository commitments;

    @Test
    void prepCandidatesAreScopedToTheAccount() {
        UUID accountA = UUID.randomUUID();
        UUID accountB = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        Prospect openObjection = prospectService.createForMapping(accountA, user, "Alpha", List.of("alpha.com"));
        Prospect resolvedOnly = prospectService.createForMapping(accountA, user, "Amber", List.of("amber.com"));
        Prospect openCommitment = prospectService.createForMapping(accountB, user, "Beta", List.of("beta.com"));

        objections.save(new Objection().setProspectId(openObjection.getId())
                .setType(ObjectionType.SECURITY).setQuote("needs SSO").setStatus(ObjectionStatus.OPEN));
        objections.save(new Objection().setProspectId(resolvedOnly.getId())
                .setType(ObjectionType.PRICING).setQuote("too pricey").setStatus(ObjectionStatus.RESOLVED));
        commitments.save(new Commitment().setProspectId(openCommitment.getId())
                .setMadeBy(Party.US).setText("Send SOC2").setStatus(CommitmentStatus.OPEN));

        assertThat(prospectService.prepCandidates(accountA))
                .extracting(Prospect::getId).containsExactly(openObjection.getId());
        assertThat(prospectService.prepCandidates(accountB))
                .extracting(Prospect::getId).containsExactly(openCommitment.getId());
        assertThat(prospectService.prepCandidates(null)).isEmpty();

        assertThat(prospectService.prepCandidates())
                .extracting(Prospect::getId).contains(openObjection.getId(), openCommitment.getId());
    }
}
