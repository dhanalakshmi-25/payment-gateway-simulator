package dev.dhanalakshmi.paymentgateway.connector.iso8583;

import dev.dhanalakshmi.paymentgateway.connector.spi.AcquirerConnector;
import org.jpos.iso.ISOException;
import org.jpos.iso.ISOMsg;
import org.jpos.iso.ISOPackager;

import java.io.IOException;
import java.math.BigDecimal;

public class Iso8583CardConnector implements AcquirerConnector {

    private static final String PURCHASE_PROCESSING_CODE = "000000";
    private static final String CURRENCY_CODE_INR = "356";

    private final Iso8583ChannelPool pool;
    private final ISOPackager packager;

    public Iso8583CardConnector(Iso8583ChannelPool pool, ISOPackager packager) {
        this.pool = pool;
        this.packager = packager;
    }

    @Override
    public String id() {
        return "card-mock-iso8583";
    }

    @Override
    public AuthorizationResult authorize(AuthorizationRequest request) {
        if (!"INR".equals(request.currency())) {
            return new AuthorizationResult(AuthorizationStatus.FAILED, null, null, "unsupported currency: " + request.currency());
        }

        int stan = StanGenerator.forPaymentId(request.paymentId());
        SynchronousIso8583Channel channel;
        try {
            channel = pool.borrow();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new AuthorizationResult(AuthorizationStatus.FAILED, null, null, "interrupted while waiting for a channel");
        }

        try {
            ISOMsg authorizationRequest = buildAuthorizationRequest(request, stan);
            ISOMsg response = channel.send(authorizationRequest);
            return toResult(response);
        } catch (IOException | ISOException e) {
            attemptReversal(channel, stan);
            return new AuthorizationResult(AuthorizationStatus.FAILED, null, null, "switch unreachable or timed out: " + e.getMessage());
        } finally {
            pool.release(channel);
        }
    }

    private ISOMsg buildAuthorizationRequest(AuthorizationRequest request, int stan) throws ISOException {
        ISOMsg msg = new ISOMsg();
        msg.setPackager(packager);
        msg.setMTI("0100");
        msg.set(3, PURCHASE_PROCESSING_CODE);
        msg.set(4, toMinorUnitsPadded(request.amount()));
        msg.set(11, String.format("%06d", stan));
        msg.set(48, request.cardToken());
        msg.set(49, CURRENCY_CODE_INR);
        return msg;
    }

    private void attemptReversal(SynchronousIso8583Channel channel, int stan) {
        try {
            ISOMsg reversal = new ISOMsg();
            reversal.setPackager(packager);
            reversal.setMTI("0400");
            reversal.set(11, String.format("%06d", stan));
            channel.send(reversal);
        } catch (Exception ignored) {
        }
    }

    private AuthorizationResult toResult(ISOMsg response) throws ISOException {
        String responseCode = response.getString(39);
        return switch (responseCode) {
            case "00" -> new AuthorizationResult(
                    AuthorizationStatus.APPROVED, response.hasField(37) ? response.getString(37) : null, responseCode, null);
            case "51" -> new AuthorizationResult(AuthorizationStatus.DECLINED, null, responseCode, "insufficient_funds");
            case "96" -> new AuthorizationResult(AuthorizationStatus.FAILED, null, responseCode, "issuer_unreachable");
            default -> new AuthorizationResult(AuthorizationStatus.FAILED, null, responseCode, "unexpected response code");
        };
    }

    private String toMinorUnitsPadded(BigDecimal amount) {
        long minorUnits = amount.movePointRight(2).longValueExact();
        return String.format("%012d", minorUnits);
    }
}
