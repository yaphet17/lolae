package io.lolae.api.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Guards DC-2: vendor SDKs for the pluggable ports (Vertex/Spring AI, Jira, Slack, Google Meet) must
 * not be referenced outside their adapter homes. Rules use allowEmptyShould so they pass before the
 * vendor adapters exist (they arrive in later phases) and start biting the moment one leaks.
 */
@AnalyzeClasses(packages = "io.lolae.api", importOptions = ImportOption.DoNotIncludeTests.class)
class PortsAndAdaptersTest {

    @ArchTest
    static final ArchRule springAiConfinedToAiAndIntegration = noClasses()
            .that().resideOutsideOfPackages("io.lolae.api.ai..", "io.lolae.api.integration..")
            .should().dependOnClassesThat().resideInAPackage("org.springframework.ai..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule vendorClientsConfinedToIntegration = noClasses()
            .that().resideOutsideOfPackage("io.lolae.api.integration..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.google.cloud.vertexai..",
                    "com.google.adk..",
                    "com.google.genai..",
                    "com.atlassian..",
                    "com.slack..",
                    "com.google.apps.meet..")
            .allowEmptyShould(true);
}
