package modules;

import com.google.inject.AbstractModule;
import repositories.returns.InMemorySalesReturnRepository;
import repositories.returns.SalesReturnRepository;

/**
 * Dang ky binding Guice cho nghiep vu hoan ton Sales va Stock Ledger (BE-75).
 */
public class SalesReturnModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(SalesReturnRepository.class).to(InMemorySalesReturnRepository.class);
    }
}