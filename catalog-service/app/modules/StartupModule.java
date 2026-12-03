package modules;

import com.google.inject.AbstractModule;
import play.Logger;
import javax.inject.Inject;
import javax.inject.Provider;
import javax.inject.Singleton;
import com.ecwid.consul.v1.ConsulClient;
import controllers.HealthController;

public class StartupModule extends AbstractModule {
    
    public StartupModule() {
        Logger.info("[StartupModule] Constructor called - Module initializing");
    }
    
    @Override
    protected void configure() {
        Logger.info("[StartupModule] configure() called");
        // Khởi tạo sớm để tạo HealthController ngay khi ứng dụng khởi động.
        bind(ServiceInitializer.class).asEagerSingleton();
        Logger.info("[StartupModule] ServiceInitializer bound as eager singleton");
    }
    
    @Singleton
    public static class ServiceInitializer {
        @Inject
        public ServiceInitializer(ConsulClient consulClient, HealthController healthController) {
            // Khởi tạo sớm cả hai thành phần.
            Logger.info("[ServiceInitializer] ConsulModule + HealthController initialized");
        }
    }
}
