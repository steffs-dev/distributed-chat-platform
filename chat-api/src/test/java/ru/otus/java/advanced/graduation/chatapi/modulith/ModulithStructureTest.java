package ru.otus.java.advanced.graduation.chatapi.modulith;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;
import ru.otus.java.advanced.graduation.chatapi.ChatApiApplication;

/**
 * Проверяет архитектурные границы модулей.
 * Если модуль 'message' начнёт напрямую зависеть от внутренних классов 'conversation',
 * этот тест упадёт.
 */
class ModulithStructureTest {

    @Test
    void verifyModuleStructure() {
        ApplicationModules modules = ApplicationModules.of(ChatApiApplication.class);

        // Выводит структуру в консоль (для документации)
        modules.forEach(System.out::println);

        // Проверяет, что модули не нарушают границы
        modules.verify();
    }

    @Test
    void documentModules() {
        ApplicationModules modules = ApplicationModules.of(ChatApiApplication.class);

        new Documenter(modules)
                .writeModulesAsPlantUml()
                .writeIndividualModulesAsPlantUml()
                .writeModuleCanvases();
    }
}
