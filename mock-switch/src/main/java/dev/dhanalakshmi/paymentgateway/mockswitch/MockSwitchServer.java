package dev.dhanalakshmi.paymentgateway.mockswitch;

import org.jpos.iso.ISOException;
import org.jpos.iso.ISOMsg;
import org.jpos.iso.ISOPackager;
import org.jpos.iso.channel.NACChannel;
import org.jpos.iso.packager.GenericPackager;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.UUID;
import java.util.Collections;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Standalone bundled mock switch speaking this repo's own ISO 8583 field layout
 * (mock-switch-packager.xml). Same decision convention as the REST mock bank —
 * tok_decline / tok_fail / anything-else — applied to field 48 instead of an HTTP body.
 */
public class MockSwitchServer {

    private final ServerSocket serverSocket;
    private final ISOPackager packager;
    private final ExecutorService connectionHandlers = Executors.newCachedThreadPool();
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final List<Socket> acceptedSockets = Collections.synchronizedList(new ArrayList<>());

    private MockSwitchServer(ServerSocket serverSocket, ISOPackager packager) {
        this.serverSocket = serverSocket;
        this.packager = packager;
    }

    public static ISOPackager loadPackager() throws ISOException {
        InputStream xml = MockSwitchServer.class.getClassLoader().getResourceAsStream("mock-switch-packager.xml");
        if (xml == null) {
            throw new IllegalStateException("mock-switch-packager.xml not found on classpath");
        }
        return new GenericPackager(xml);
    }

    public static MockSwitchServer startOnPort(int port) {
        try {
            ISOPackager packager = loadPackager();
            ServerSocket serverSocket = new ServerSocket();
            // Rebinding to the same port right after a previous listener on it closed can hit
            // TCP TIME_WAIT (observed as a flaky BindException in CI, not reproduced locally) —
            // SO_REUSEADDR must be set before bind(), which is why this isn't new ServerSocket(port).
            serverSocket.setReuseAddress(true);
            serverSocket.bind(new InetSocketAddress(port));
            MockSwitchServer server = new MockSwitchServer(serverSocket, packager);
            Thread acceptLoop = new Thread(server::acceptConnections, "mock-switch-accept-loop");
            acceptLoop.setDaemon(true);
            acceptLoop.start();
            return server;
        } catch (ISOException | IOException e) {
            throw new IllegalStateException("failed to start mock switch on port " + port, e);
        }
    }

    public static MockSwitchServer startOnRandomPort() {
        return startOnPort(0);
    }

    public int port() {
        return serverSocket.getLocalPort();
    }

    /**
     * Closes the listening socket AND every already-accepted client connection — a real
     * "the bank connection dropped" simulation, not just "stop accepting new connections."
     */
    public void stop() {
        running.set(false);
        try {
            serverSocket.close();
        } catch (IOException ignored) {
        }
        synchronized (acceptedSockets) {
            for (Socket socket : acceptedSockets) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
            }
        }
        connectionHandlers.shutdownNow();
    }

    private void acceptConnections() {
        while (running.get()) {
            try {
                NACChannel channel = new NACChannel(packager, new byte[0]);
                channel.accept(serverSocket);
                acceptedSockets.add(channel.getSocket());
                connectionHandlers.submit(() -> handleConnection(channel));
            } catch (IOException e) {
                // server socket closed on stop(), or a client dropped mid-handshake — loop retries or exits
            }
        }
    }

    private void handleConnection(NACChannel channel) {
        try {
            while (running.get()) {
                ISOMsg request = channel.receive();
                ISOMsg response = buildResponse(request);
                channel.send(response);
            }
        } catch (Exception e) {
            // connection closed by peer, or the switch is shutting down — handler thread exits
        }
    }

    private ISOMsg buildResponse(ISOMsg request) throws ISOException {
        String mti = request.getMTI();
        ISOMsg response = new ISOMsg();
        response.setPackager(packager);

        switch (mti) {
            case "0100" -> buildAuthorizationResponse(request, response);
            case "0400" -> buildReversalResponse(request, response);
            case "0800" -> buildHeartbeatResponse(request, response);
            default -> {
                response.setMTI(incrementMti(mti));
                response.set(39, "12");
            }
        }
        return response;
    }

    private void buildAuthorizationResponse(ISOMsg request, ISOMsg response) throws ISOException {
        response.setMTI("0110");
        response.set(11, request.getString(11));
        String cardToken = request.hasField(48) ? request.getString(48) : "";

        if (cardToken.startsWith("tok_decline")) {
            response.set(39, "51");
        } else if (cardToken.startsWith("tok_fail")) {
            response.set(39, "96");
        } else {
            response.set(39, "00");
            response.set(37, generateRrn());
        }
    }

    private void buildReversalResponse(ISOMsg request, ISOMsg response) throws ISOException {
        response.setMTI("0410");
        response.set(11, request.getString(11));
        response.set(39, "00");
    }

    private void buildHeartbeatResponse(ISOMsg request, ISOMsg response) throws ISOException {
        response.setMTI("0810");
        response.set(11, request.getString(11));
        response.set(39, "00");
    }

    private String incrementMti(String mti) {
        int mtiValue = Integer.parseInt(mti);
        return String.format("%04d", mtiValue + 10);
    }

    private String generateRrn() {
        long value = Math.abs(UUID.randomUUID().getLeastSignificantBits()) % 1_000_000_000_000L;
        return String.format("%012d", value);
    }
}
