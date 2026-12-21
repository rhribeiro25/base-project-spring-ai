package com.rhribeiro.poc.architecture;

import com.rhribeiro.poc.application.port.out.ChatModelPort;
import com.rhribeiro.poc.application.port.out.ConversationalChatModelPort;
import com.rhribeiro.poc.application.port.out.KnowledgeStorePort;
import com.rhribeiro.poc.application.port.out.RagModelPort;
import com.rhribeiro.poc.application.port.out.StructuredChatModelPort;
import com.rhribeiro.poc.application.port.out.ToolCallingChatModelPort;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

@AnalyzeClasses(packages = "com.rhribeiro.poc", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {
    @ArchTest
    static final ArchRule domainIsIndependent = noClasses().that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideOutsideOfPackages("..domain..", "java..");

    @ArchTest
    static final ArchRule applicationPointsInward = noClasses().that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideOutsideOfPackages("..application..", "..domain..", "java..");

    @ArchTest
    static final ArchRule inboundAdaptersDoNotDependOnOutboundAdapters = noClasses()
            .that().resideInAPackage("..infrastructure.adapter.in..")
            .should().dependOnClassesThat().resideInAPackage("..infrastructure.adapter.out..");

    @ArchTest
    static final ArchRule adaptersDoNotDependOnConfiguration = noClasses()
            .that().resideInAPackage("..infrastructure.adapter..")
            .should().dependOnClassesThat().resideInAPackage("..infrastructure.config..");

    @ArchTest
    static final ArchRule outboundAiAdaptersImplementAnApplicationPort = classes()
            .that().resideInAPackage("..infrastructure.adapter.out.ai.ollama..")
            .and().haveSimpleNameEndingWith("Adapter")
            .should().implement(ChatModelPort.class)
            .orShould().implement(ConversationalChatModelPort.class)
            .orShould().implement(StructuredChatModelPort.class)
            .orShould().implement(ToolCallingChatModelPort.class)
            .orShould().implement(RagModelPort.class);

    @ArchTest
    static final ArchRule knowledgeStoreAdaptersImplementTheApplicationPort = classes()
            .that().haveSimpleNameEndingWith("KnowledgeStoreAdapter")
            .should().implement(KnowledgeStorePort.class);

    @ArchTest
    static final ArchRule topLevelPackagesAreFreeOfCycles = slices()
            .matching("com.rhribeiro.poc.(*)..")
            .should().beFreeOfCycles();
}
