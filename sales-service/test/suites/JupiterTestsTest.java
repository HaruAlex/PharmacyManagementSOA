package suites;

import org.junit.Test;
import org.junit.platform.launcher.Launcher;
import org.junit.platform.launcher.LauncherDiscoveryRequest;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;
import org.junit.platform.launcher.listeners.TestExecutionSummary;

import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectPackage;

public class JupiterTestsTest {
    @Test
    public void runSalesJupiterTests() {
        LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
                .selectors(
                        selectPackage("clients"),
                        selectPackage("services"),
                        selectPackage("security"),
                        selectPackage("controllers"))
                .build();
        SummaryGeneratingListener listener = new SummaryGeneratingListener();
        LauncherFactory.create().execute(request, listener);

        TestExecutionSummary summary = listener.getSummary();
        String failures = summary.getFailures().stream()
                .map(failure -> failure.getTestIdentifier().getDisplayName()
                        + ": " + failure.getException())
                .collect(Collectors.joining("\n"));

        System.out.printf("Sales JUnit 5 tests: %d found, %d successful%n",
                summary.getTestsFoundCount(), summary.getTestsSucceededCount());
        assertTrue("No Sales JUnit 5 tests were discovered", summary.getTestsFoundCount() > 0);
        assertEquals(failures, 0, summary.getTotalFailureCount());
    }
}
