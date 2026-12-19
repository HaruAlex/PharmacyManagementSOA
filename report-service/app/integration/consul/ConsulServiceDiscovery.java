package integration.consul;

import com.typesafe.config.Config;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * ConsulServiceDiscovery - Simple service discovery for Report Service.
 * 
 * Discovers service URLs from Consul or falls back to hardcoded URLs for development.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
@Singleton
public class ConsulServiceDiscovery {
    
    private final String salesServiceUrl;
    private final String inventoryServiceUrl;
    private final String catalogServiceUrl;
    
    @Inject
    public ConsulServiceDiscovery(Config config) {
        // For development, use hardcoded URLs
        // In production, integrate with Consul properly
        this.salesServiceUrl = config.hasPath("sales.service-url")
            ? config.getString("sales.service-url")
            : "http://localhost:9005";
        
        this.inventoryServiceUrl = config.hasPath("inventory.service-url")
            ? config.getString("inventory.service-url")
            : "http://localhost:9003";
        
        this.catalogServiceUrl = config.hasPath("catalog.service-url")
            ? config.getString("catalog.service-url")
            : "http://localhost:9002";
    }
    
    /**
     * Discover service URL by service name.
     * 
     * @param serviceName Service name (e.g., "sales-service", "inventory-service")
     * @return CompletionStage with service base URL
     */
    public CompletionStage<String> discoverService(String serviceName) {
        String url;
        
        switch (serviceName) {
            case "sales-service":
                url = salesServiceUrl;
                break;
            case "inventory-service":
                url = inventoryServiceUrl;
                break;
            case "catalog-service":
                url = catalogServiceUrl;
                break;
            default:
                return CompletableFuture.failedFuture(
                    new IllegalArgumentException("Unknown service: " + serviceName)
                );
        }
        
        return CompletableFuture.completedFuture(url);
    }
}
