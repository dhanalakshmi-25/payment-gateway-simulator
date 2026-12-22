package dev.dhanalakshmi.paymentgateway.mockswitch;

import java.util.concurrent.CountDownLatch;

/**
 * Standalone entry point so the bundled mock switch can run as its own process
 * (docker-compose, manual exploration via a raw ISO 8583 client) rather than
 * only inside tests. The accept loop runs on a daemon thread (tests rely on that
 * to avoid leaking non-daemon threads), so this process must block itself rather
 * than assume a background thread will keep the JVM alive.
 */
public final class MockSwitchServerApp {

    private MockSwitchServerApp() {
    }

    public static void main(String[] args) throws InterruptedException {
        int port = Integer.parseInt(System.getenv().getOrDefault("MOCK_SWITCH_PORT", "18583"));
        MockSwitchServer server = MockSwitchServer.startOnPort(port);
        System.out.println("mock switch listening on :" + server.port() + " (ISO 8583 over TCP)");
        new CountDownLatch(1).await();
    }
}
