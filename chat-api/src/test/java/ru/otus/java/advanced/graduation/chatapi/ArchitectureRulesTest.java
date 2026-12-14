package ru.otus.java.advanced.graduation.chatapi;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;

@AnalyzeClasses(packages = "ru.otus.java.advanced.graduation.chatapi",
        importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureRulesTest {

    @ArchTest
    static final ArchRule controllersDoNotTouchRepositories = noClasses()
            .that().haveSimpleNameEndingWith("Controller")
            .should().dependOnClassesThat().haveSimpleNameEndingWith("Repository")
            .because("контроллер обращается к домену через сервис/фасад");

    @ArchTest
    static final ArchRule noFieldInjection = noFields()
            .should().beAnnotatedWith(org.springframework.beans.factory.annotation.Autowired.class)
            .because("внедрение только через конструктор");

    @ArchTest
    static final ArchRule servicesAreNotControllers = noClasses()
            .that().haveSimpleNameEndingWith("ServiceImpl")
            .should().beAnnotatedWith(org.springframework.web.bind.annotation.RestController.class);
}