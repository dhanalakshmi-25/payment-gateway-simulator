package dev.dhanalakshmi.paymentgateway.connector.cardmock.mockbank;

import java.util.concurrent.CountDownLatch;

/**
 * Standalone entry point so the bundled mock bank can run as its own process
 * (docker-compose, manual exploration via curl) rather than only inside tests.
 */
public final class MockBankServerApp {

    private MockBankServerApp() {
    }

    public static void main(String[] args) throws InterruptedException {
        int port = Integer.parseInt(System.getenv().getOrDefault("MOCK_BANK_PORT", "18081"));
        MockBankServer server = MockBankServer.startOnPort(port);
        System.out.println("mock bank listening on :" + server.port() + " (POST /mock-bank/authorize)");
        new CountDownLatch(1).await();
    }
}
