package dev.dhanalakshmi.paymentgateway.connector.iso8583;

import org.jpos.iso.ISOException;
import org.jpos.iso.ISOMsg;
import org.jpos.iso.ISOPackager;
import org.jpos.iso.channel.NACChannel;

import java.io.IOException;

/**
 * One persistent TCP session to the switch. send() connects lazily and reconnects lazily —
 * a failed send/heartbeat closes the channel, and the next call simply builds a fresh one.
 * Recovery is driven by the next real use, never by a background retry loop.
 */
public class SynchronousIso8583Channel {

    private final String host;
    private final int port;
    private final ISOPackager packager;
    private NACChannel channel;

    public SynchronousIso8583Channel(String host, int port, ISOPackager packager) {
        this.host = host;
        this.port = port;
        this.packager = packager;
    }

    public synchronized ISOMsg send(ISOMsg request) throws IOException, ISOException {
        ensureConnected();
        try {
            channel.send(request);
            return channel.receive();
        } catch (IOException | ISOException e) {
            close();
            throw e;
        }
    }

    public synchronized boolean heartbeat(ISOMsg heartbeatRequest) {
        try {
            send(heartbeatRequest);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public synchronized boolean isConnected() {
        return channel != null && channel.isConnected();
    }

    public synchronized void close() {
        if (channel != null) {
            try {
                channel.disconnect();
            } catch (IOException ignored) {
            }
            channel = null;
        }
    }

    private void ensureConnected() throws IOException, ISOException {
        if (channel == null) {
            NACChannel newChannel = new NACChannel(host, port, packager, new byte[0]);
            newChannel.connect();
            channel = newChannel;
        }
    }
}
