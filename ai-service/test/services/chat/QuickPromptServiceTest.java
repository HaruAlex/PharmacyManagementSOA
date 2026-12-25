package services.chat;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class QuickPromptServiceTest {
    private final QuickPromptService service = new QuickPromptService();

    @Test
    void returnsRoleAndPageAppropriatePromptsWithoutLeakingAdminPrompts() {
        List<String> spPos = service.getPrompts("SP", "sales/pos.html");
        assertThat(spPos).isNotEmpty().anyMatch(p -> p.contains("đơn thuốc"));

        List<String> whStocktake = service.getPrompts("WH", "inventory/stocktakes-list.html");
        assertThat(whStocktake).isNotEmpty().anyMatch(p -> p.contains("kiểm kê"));

        List<String> spAdminAttempt = service.getPrompts("SP", "admin/users-list.html");
        assertThat(spAdminAttempt).noneMatch(p -> p.toLowerCase().contains("khóa tài khoản"));

        List<String> adAdmin = service.getPrompts("AD", "admin/users-list.html");
        assertThat(adAdmin).anyMatch(p -> p.contains("RBAC"));
    }
}
