package dev.dhanalakshmi.paymentgateway.core.application;

import dev.dhanalakshmi.paymentgateway.connector.spi.AcquirerConnector;
import dev.dhanalakshmi.paymentgateway.core.domain.idempotency.IdempotencyGuard;
import dev.dhanalakshmi.paymentgateway.core.domain.ledger.LedgerService;
import dev.dhanalakshmi.paymentgateway.core.domain.order.Order;
import dev.dhanalakshmi.paymentgateway.core.domain.order.OrderNotFoundException;
import dev.dhanalakshmi.paymentgateway.core.domain.order.OrderRepository;
import dev.dhanalakshmi.paymentgateway.core.domain.payment.InitiatePaymentCommand;
import dev.dhanalakshmi.paymentgateway.core.domain.payment.Payment;
import dev.dhanalakshmi.paymentgateway.core.domain.payment.PaymentRepository;

import java.util.UUID;

public class PaymentService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final AcquirerConnector connector;
    private final LedgerService ledgerService;
    private final IdempotencyGuard idempotencyGuard;

    public PaymentService(
            OrderRepository orderRepository,
            PaymentRepository paymentRepository,
            AcquirerConnector connector,
            LedgerService ledgerService,
            IdempotencyGuard idempotencyGuard) {
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.connector = connector;
        this.ledgerService = ledgerService;
        this.idempotencyGuard = idempotencyGuard;
    }

    public Payment initiate(InitiatePaymentCommand command) {
        UUID candidatePaymentId = UUID.randomUUID();
        IdempotencyGuard.Decision decision =
                idempotencyGuard.claim(command.idempotencyKey(), command.requestHash(), candidatePaymentId);

        if (decision.outcome() == IdempotencyGuard.Outcome.REPLAY) {
            return paymentRepository.findById(decision.existingPaymentId())
                    .orElseThrow(() -> new IllegalStateException(
                            "idempotency record points at a missing payment: " + decision.existingPaymentId()));
        }

        Order order = orderRepository.findById(command.orderId())
                .orElseThrow(() -> new OrderNotFoundException(command.orderId()));

        Payment payment = Payment.create(candidatePaymentId, order.id(), order.merchantId(), order.amount(), command.cardToken());
        paymentRepository.save(payment);

        AcquirerConnector.AuthorizationResult result = connector.authorize(new AcquirerConnector.AuthorizationRequest(
                payment.id(), payment.amount().amount(), payment.amount().currency(), payment.cardToken()));

        switch (result.status()) {
            case APPROVED -> {
                payment.markCaptured(result.acquirerReference());
                ledgerService.postCapture(order.merchantId(), payment.id(), payment.amount());
                order.markPaid();
                orderRepository.save(order);
            }
            case DECLINED -> payment.markDeclined(result.declineReason());
            case FAILED -> payment.markFailed(result.declineReason());
        }

        paymentRepository.save(payment);
        return payment;
    }
}
