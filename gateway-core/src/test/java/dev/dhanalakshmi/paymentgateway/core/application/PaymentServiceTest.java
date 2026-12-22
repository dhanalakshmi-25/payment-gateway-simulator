package dev.dhanalakshmi.paymentgateway.core.application;

import dev.dhanalakshmi.paymentgateway.connector.spi.AcquirerConnector;
import dev.dhanalakshmi.paymentgateway.core.domain.common.Money;
import dev.dhanalakshmi.paymentgateway.core.domain.idempotency.IdempotencyGuard;
import dev.dhanalakshmi.paymentgateway.core.domain.ledger.LedgerAccountId;
import dev.dhanalakshmi.paymentgateway.core.domain.ledger.LedgerService;
import dev.dhanalakshmi.paymentgateway.core.domain.order.Order;
import dev.dhanalakshmi.paymentgateway.core.domain.order.OrderRepository;
import dev.dhanalakshmi.paymentgateway.core.domain.order.OrderStatus;
import dev.dhanalakshmi.paymentgateway.core.domain.payment.InitiatePaymentCommand;
import dev.dhanalakshmi.paymentgateway.core.domain.payment.Payment;
import dev.dhanalakshmi.paymentgateway.core.domain.payment.PaymentRepository;
import dev.dhanalakshmi.paymentgateway.core.domain.payment.PaymentStatus;
import dev.dhanalakshmi.paymentgateway.core.infrastructure.memory.InMemoryIdempotencyKeyRepository;
import dev.dhanalakshmi.paymentgateway.core.infrastructure.memory.InMemoryLedgerRepository;
import dev.dhanalakshmi.paymentgateway.core.infrastructure.memory.InMemoryOrderRepository;
import dev.dhanalakshmi.paymentgateway.core.infrastructure.memory.InMemoryPaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class PaymentServiceTest {

    private final OrderRepository orderRepository = new InMemoryOrderRepository();
    private final PaymentRepository paymentRepository = new InMemoryPaymentRepository();
    private final InMemoryLedgerRepository ledgerRepository = new InMemoryLedgerRepository();
    private final LedgerService ledgerService = new LedgerService(ledgerRepository);
    private final IdempotencyGuard idempotencyGuard = new IdempotencyGuard(new InMemoryIdempotencyKeyRepository());
    private final AcquirerConnector connector = Mockito.mock(AcquirerConnector.class);
    private final PaymentService paymentService =
            new PaymentService(orderRepository, paymentRepository, connector, ledgerService, idempotencyGuard);

    private Order order;

    @BeforeEach
    void setUp() {
        order = Order.create(UUID.randomUUID(), Money.of(new BigDecimal("1000.00"), "INR"), "receipt-1");
        orderRepository.save(order);
    }

    @Test
    void approvedAuthorizationCapturesAndPostsLedgerEntries() {
        when(connector.authorize(any())).thenReturn(new AcquirerConnector.AuthorizationResult(
                AcquirerConnector.AuthorizationStatus.APPROVED, "ACQ-1", "00", null));

        Payment payment = paymentService.initiate(new InitiatePaymentCommand(order.id(), "tok_123", "key-1", "hash-a"));

        assertThat(payment.status()).isEqualTo(PaymentStatus.CAPTURED);
        assertThat(orderRepository.findById(order.id()).orElseThrow().status()).isEqualTo(OrderStatus.PAID);
        assertThat(ledgerRepository.balanceOf(LedgerAccountId.merchant(order.merchantId()))).isEqualTo(order.amount());
    }

    @Test
    void declinedAuthorizationNeverTouchesTheLedger() {
        when(connector.authorize(any())).thenReturn(new AcquirerConnector.AuthorizationResult(
                AcquirerConnector.AuthorizationStatus.DECLINED, null, "51", "insufficient_funds"));

        Payment payment = paymentService.initiate(new InitiatePaymentCommand(order.id(), "tok_123", "key-1", "hash-a"));

        assertThat(payment.status()).isEqualTo(PaymentStatus.DECLINED);
        assertThat(ledgerRepository.findAll()).isEmpty();
    }

    @Test
    void replayingTheSameIdempotencyKeyDoesNotCallTheConnectorAgain() {
        when(connector.authorize(any())).thenReturn(new AcquirerConnector.AuthorizationResult(
                AcquirerConnector.AuthorizationStatus.APPROVED, "ACQ-1", "00", null));

        Payment first = paymentService.initiate(new InitiatePaymentCommand(order.id(), "tok_123", "key-1", "hash-a"));
        Mockito.verify(connector, Mockito.times(1)).authorize(any());

        Payment replayed = paymentService.initiate(new InitiatePaymentCommand(order.id(), "tok_123", "key-1", "hash-a"));

        assertThat(replayed.id()).isEqualTo(first.id());
        Mockito.verify(connector, Mockito.times(1)).authorize(any());
    }
}
