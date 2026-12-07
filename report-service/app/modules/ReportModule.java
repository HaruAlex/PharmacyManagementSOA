package modules;

import com.google.inject.AbstractModule;
import repositories.reports.ExpiryReportRepository;
import repositories.reports.InMemoryExpiryReportRepository;
import repositories.reports.InMemoryInventoryReportRepository;
import repositories.reports.InMemoryStockTransferReportRepository;
import repositories.reports.InventoryReportRepository;
import repositories.reports.StockTransferReportRepository;

/**
 * Dang ky binding Guice cho cac bao cao thuoc Report Service.
 */
public class ReportModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(InventoryReportRepository.class).to(InMemoryInventoryReportRepository.class);
        bind(ExpiryReportRepository.class).to(InMemoryExpiryReportRepository.class);
        bind(StockTransferReportRepository.class).to(InMemoryStockTransferReportRepository.class);
    }
}