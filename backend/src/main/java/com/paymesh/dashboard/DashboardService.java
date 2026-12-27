package com.paymesh.dashboard;

import com.paymesh.account.AccountRepository;
import com.paymesh.customer.CustomerRepository;
import com.paymesh.events.PaymentEvent;
import com.paymesh.events.PaymentEventRepository;
import com.paymesh.ledger.LedgerEntry;
import com.paymesh.ledger.LedgerEntryRepository;
import com.paymesh.payment.Payment;
import com.paymesh.payment.PaymentRepository;
import com.paymesh.payment.PaymentService;
import com.paymesh.payment.PaymentStatus;
import com.paymesh.refund.RefundRepository;
import com.paymesh.refund.RefundService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    public record SummaryDto(
            BigDecimal totalProcessedVolume,
            long successfulPayments,
            long failedPayments,
            long pendingTransactions,
            BigDecimal totalRefunds,
            double successRate,
            long totalCustomers,
            long totalAccounts,
            boolean ledgerBalanced,
            long pendingOutboxEvents,
            String environment,
            boolean kafkaEnabled,
            boolean redisEnabled,
            List<PaymentService.PaymentDto> recentPayments,
            List<RefundService.RefundDto> recentRefunds
    ) {}

    public record TrendPointDto(
            String date,
            BigDecimal volume,
            long successful,
            long failed,
            long pending
    ) {}

    public record DistributionItemDto(String name, long count, BigDecimal volume) {}

    public record DistributionDto(
            List<DistributionItemDto> byStatus,
            List<DistributionItemDto> byMethod
    ) {}

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final LedgerEntryRepository ledgerRepository;
    private final PaymentEventRepository eventRepository;
    private final String environment;
    private final boolean kafkaEnabled;
    private final boolean redisEnabled;

    public DashboardService(
            PaymentRepository paymentRepository,
            RefundRepository refundRepository,
            CustomerRepository customerRepository,
            AccountRepository accountRepository,
            LedgerEntryRepository ledgerRepository,
            PaymentEventRepository eventRepository,
            @Value("${paymesh.environment:SIMULATION}") String environment,
            @Value("${paymesh.kafka.enabled:false}") boolean kafkaEnabled,
            @Value("${paymesh.redis.enabled:false}") boolean redisEnabled
    ) {
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.customerRepository = customerRepository;
        this.accountRepository = accountRepository;
        this.ledgerRepository = ledgerRepository;
        this.eventRepository = eventRepository;
        this.environment = environment;
        this.kafkaEnabled = kafkaEnabled;
        this.redisEnabled = redisEnabled;
    }

    @Transactional(readOnly = true)
    public SummaryDto getSummary(int days) {
        List<PaymentStatus> settledStatuses = List.of(
                PaymentStatus.CAPTURED, PaymentStatus.PARTIALLY_REFUNDED, PaymentStatus.REFUNDED
        );
        BigDecimal totalVolume = paymentRepository.sumAmountByStatusIn(settledStatuses);
        long successful = paymentRepository.countByStatus(PaymentStatus.CAPTURED)
                + paymentRepository.countByStatus(PaymentStatus.PARTIALLY_REFUNDED)
                + paymentRepository.countByStatus(PaymentStatus.REFUNDED);
        long failed = paymentRepository.countByStatus(PaymentStatus.FAILED);
        long pending = paymentRepository.countByStatus(PaymentStatus.CREATED)
                + paymentRepository.countByStatus(PaymentStatus.PROCESSING)
                + paymentRepository.countByStatus(PaymentStatus.AUTHORIZED)
                + paymentRepository.countByStatus(PaymentStatus.REFUND_PENDING);

        BigDecimal totalRefunds = refundRepository.sumSucceededRefunds();
        long totalAttempts = successful + failed;
        double successRate = totalAttempts == 0 ? 100.0
                : BigDecimal.valueOf(successful * 100.0 / totalAttempts).setScale(1, RoundingMode.HALF_UP).doubleValue();

        BigDecimal debits = ledgerRepository.sumByEntryType(LedgerEntry.EntryType.DEBIT);
        BigDecimal credits = ledgerRepository.sumByEntryType(LedgerEntry.EntryType.CREDIT);
        boolean balanced = debits.compareTo(credits) == 0;

        List<PaymentService.PaymentDto> recentPayments = paymentRepository
                .findAll(PageRequest.of(0, 8, Sort.by(Sort.Direction.DESC, "createdAt")))
                .stream().map(PaymentService.PaymentDto::from).toList();

        List<RefundService.RefundDto> recentRefunds = refundRepository
                .findAll(PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "createdAt")))
                .stream().map(RefundService.RefundDto::from).toList();

        return new SummaryDto(
                totalVolume,
                successful,
                failed,
                pending,
                totalRefunds,
                successRate,
                customerRepository.count(),
                accountRepository.count(),
                balanced,
                eventRepository.countByStatus(PaymentEvent.Status.PENDING),
                environment,
                kafkaEnabled,
                redisEnabled,
                recentPayments,
                recentRefunds
        );
    }

    @Transactional(readOnly = true)
    public List<TrendPointDto> getTrends(int days) {
        int safeDays = Math.max(7, Math.min(days, 90));
        LocalDate end = LocalDate.now(ZoneOffset.UTC);
        LocalDate start = end.minusDays(safeDays - 1L);

        Instant fromInstant = start.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant toInstant = end.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        List<Payment> payments = paymentRepository.findByCreatedAtBetweenOrderByCreatedAtAsc(fromInstant, toInstant);
        Map<LocalDate, TrendAccumulator> map = new LinkedHashMap<>();
        for (int i = 0; i < safeDays; i++) {
            map.put(start.plusDays(i), new TrendAccumulator());
        }

        for (Payment p : payments) {
            LocalDate day = p.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate();
            TrendAccumulator acc = map.get(day);
            if (acc == null) continue;
            if (p.getStatus() == PaymentStatus.CAPTURED
                    || p.getStatus() == PaymentStatus.PARTIALLY_REFUNDED
                    || p.getStatus() == PaymentStatus.REFUNDED) {
                acc.successful++;
                acc.volume = acc.volume.add(p.getAmount());
            } else if (p.getStatus() == PaymentStatus.FAILED) {
                acc.failed++;
            } else if (p.getStatus() != PaymentStatus.CANCELLED) {
                acc.pending++;
            }
        }

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM dd");
        List<TrendPointDto> result = new ArrayList<>();
        map.forEach((date, acc) -> result.add(new TrendPointDto(
                date.format(fmt), acc.volume, acc.successful, acc.failed, acc.pending
        )));
        return result;
    }

    @Transactional(readOnly = true)
    public DistributionDto getDistribution() {
        List<Payment> all = paymentRepository.findAll();
        Map<PaymentStatus, long[]> statusCount = new EnumMap<>(PaymentStatus.class);
        Map<PaymentStatus, BigDecimal> statusVol = new EnumMap<>(PaymentStatus.class);
        Map<Payment.PaymentMethod, long[]> methodCount = new EnumMap<>(Payment.PaymentMethod.class);
        Map<Payment.PaymentMethod, BigDecimal> methodVol = new EnumMap<>(Payment.PaymentMethod.class);

        for (Payment p : all) {
            statusCount.computeIfAbsent(p.getStatus(), k -> new long[1])[0]++;
            statusVol.merge(p.getStatus(), p.getAmount(), BigDecimal::add);

            methodCount.computeIfAbsent(p.getPaymentMethod(), k -> new long[1])[0]++;
            methodVol.merge(p.getPaymentMethod(), p.getAmount(), BigDecimal::add);
        }

        List<DistributionItemDto> byStatus = statusCount.entrySet().stream()
                .map(e -> new DistributionItemDto(e.getKey().name(), e.getValue()[0], statusVol.getOrDefault(e.getKey(), BigDecimal.ZERO)))
                .toList();

        List<DistributionItemDto> byMethod = methodCount.entrySet().stream()
                .map(e -> new DistributionItemDto(e.getKey().name(), e.getValue()[0], methodVol.getOrDefault(e.getKey(), BigDecimal.ZERO)))
                .toList();

        return new DistributionDto(byStatus, byMethod);
    }

    private static class TrendAccumulator {
        BigDecimal volume = BigDecimal.ZERO;
        long successful = 0;
        long failed = 0;
        long pending = 0;
    }
}
