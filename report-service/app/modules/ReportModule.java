package modules;

import com.google.inject.AbstractModule;
import repositories.reports.ExpiryReportRepository;
import repositories.reports.InMemoryExpiryReportRepository;
import repositories.reports.InMemoryInventoryReportRepository;
import repositories.reports.InMemoryStockTransferReportRepository;
import repositories.reports.InventoryReportRepository;
import repositories.reports.StockTransferReportRepository;
// BE-99, BE-102, BE-103: Import JDBC implementations
import repositories.reports.JdbcInventoryReportRepository;
import repositories.reports.JdbcExpiryReportRepository;
import repositories.reports.JdbcStockTransferReportRepository;
// BE-100, BE-101: Import Purchase and Supplier Debt repositories
import repositories.reports.PurchaseReportRepository;
import repositories.reports.JdbcPurchaseReportRepository;
import repositories.reports.SupplierDebtRepository;
import repositories.reports.JdbcSupplierDebtRepository;

/**
 * Dang ky binding Guice cho cac bao cao thuoc Report Service.
 */
public class ReportModule extends AbstractModule {

    @Override
    protected void configure() {
        // BE-99, BE-102, BE-103: Changed from in-memory to JDBC implementations
        bind(InventoryReportRepository.class).to(JdbcInventoryReportRepository.class);
        bind(ExpiryReportRepository.class).to(JdbcExpiryReportRepository.class);
        bind(StockTransferReportRepository.class).to(JdbcStockTransferReportRepository.class);
        
        // BE-100, BE-101: Purchase and Supplier Debt repositories
        bind(PurchaseReportRepository.class).to(JdbcPurchaseReportRepository.class);
        bind(SupplierDebtRepository.class).to(JdbcSupplierDebtRepository.class);
    }
}