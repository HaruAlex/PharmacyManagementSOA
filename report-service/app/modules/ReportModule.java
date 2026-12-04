package modules;

import com.google.inject.AbstractModule;
import repositories.reports.InMemoryInventoryReportRepository;
import repositories.reports.InventoryReportRepository;

/**
 * Đăng ký binding Guice cho Report Service (BE-99).
 */
public class ReportModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(InventoryReportRepository.class).to(InMemoryInventoryReportRepository.class);
    }
}