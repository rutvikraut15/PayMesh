package com.paymesh.seed;

import com.paymesh.account.Account;
import com.paymesh.account.AccountRepository;
import com.paymesh.account.AccountService;
import com.paymesh.audit.AuditService;
import com.paymesh.customer.Customer;
import com.paymesh.customer.CustomerRepository;
import com.paymesh.ledger.LedgerEntry;
import com.paymesh.ledger.LedgerService;
import com.paymesh.payment.Payment;
import com.paymesh.payment.PaymentAttempt;
import com.paymesh.payment.PaymentAttemptRepository;
import com.paymesh.payment.PaymentRepository;
import com.paymesh.payment.PaymentStatus;
import com.paymesh.reconciliation.ReconciliationService;
import com.paymesh.refund.Refund;
import com.paymesh.refund.RefundRepository;
import com.paymesh.user.Role;
import com.paymesh.user.User;
import com.paymesh.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final boolean seedEnabled;
    private final String adminEmail;
    private final String adminPassword;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final AccountService accountService;
    private final PaymentRepository paymentRepository;
    private final PaymentAttemptRepository attemptRepository;
    private final RefundRepository refundRepository;
    private final LedgerService ledgerService;
    private final ReconciliationService reconciliationService;
    private final AuditService auditService;

    public DataSeeder(
            @Value("${paymesh.seed.enabled:true}") boolean seedEnabled,
            @Value("${paymesh.seed.admin-email:admin@paymesh.dev}") String adminEmail,
            @Value("${paymesh.seed.admin-password:Admin@PayMesh2026!}") String adminPassword,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            CustomerRepository customerRepository,
            AccountRepository accountRepository,
            AccountService accountService,
            PaymentRepository paymentRepository,
            PaymentAttemptRepository attemptRepository,
            RefundRepository refundRepository,
            LedgerService ledgerService,
            ReconciliationService reconciliationService,
            AuditService auditService
    ) {
        this.seedEnabled = seedEnabled;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.customerRepository = customerRepository;
        this.accountRepository = accountRepository;
        this.accountService = accountService;
        this.paymentRepository = paymentRepository;
        this.attemptRepository = attemptRepository;
        this.refundRepository = refundRepository;
        this.ledgerService = ledgerService;
        this.reconciliationService = reconciliationService;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!seedEnabled) return;

        seedUsers();
        if (customerRepository.count() > 0) {
            return;
        }

        log.info("Seeding PayMesh SIMULATION demo dataset...");

        Account clearingUsd = accountService.getOrCreateClearingAccount("USD");

        List<Customer> customers = List.of(
                createCustomer("CUS_MERIDIAN", "Meridian Cloud Corp", "billing@meridiancloud.example", "Meridian Cloud", "US", "LOW"),
                createCustomer("CUS_NORTHSTAR", "Northstar Logistics", "ap@northstar.example", "Northstar Freight", "US", "LOW"),
                createCustomer("CUS_HELIOS", "Helios BioLabs", "finance@heliosbio.example", "Helios BioLabs", "DE", "MEDIUM"),
                createCustomer("CUS_KESTREL", "Kestrel Analytics", "treasury@kestrel.example", "Kestrel Systems", "GB", "LOW"),
                createCustomer("CUS_VERDANT", "Verdant Commerce", "ops@verdant.example", "Verdant Retail", "CA", "MEDIUM"),
                createCustomer("CUS_SOLARIS", "Solaris Robotics", "payments@solaris.example", "Solaris Robotics", "US", "LOW")
        );

        List<Account> accounts = List.of(
                createAccount(customers.get(0), "PM-USD-1001", "Meridian Operating USD", "250000.00"),
                createAccount(customers.get(1), "PM-USD-1002", "Northstar Settlement USD", "185000.00"),
                createAccount(customers.get(2), "PM-USD-1003", "Helios Treasury USD", "142000.00"),
                createAccount(customers.get(3), "PM-USD-1004", "Kestrel Reserve USD", "98000.00"),
                createAccount(customers.get(4), "PM-USD-1005", "Verdant Clearing USD", "115000.00"),
                createAccount(customers.get(5), "PM-USD-1006", "Solaris Capital USD", "210000.00")
        );

        Instant now = Instant.now();

        // Seed 24 payments spanning the past 14 days with realistic statuses & balanced ledger entries
        seedCaptured(customers.get(0), accounts.get(0), clearingUsd, "12450.00", Payment.PaymentMethod.WIRE, "Annual Enterprise Platform License", now.minus(13, ChronoUnit.DAYS), "SEED-PAY-01");
        seedCaptured(customers.get(1), accounts.get(1), clearingUsd, "4280.50", Payment.PaymentMethod.ACH, "Freight Settlement Batch #402", now.minus(12, ChronoUnit.DAYS), "SEED-PAY-02");
        seedCaptured(customers.get(2), accounts.get(2), clearingUsd, "8950.00", Payment.PaymentMethod.CARD, "Lab Instrumentation Lease", now.minus(11, ChronoUnit.DAYS), "SEED-PAY-03");
        seedCaptured(customers.get(3), accounts.get(3), clearingUsd, "3120.00", Payment.PaymentMethod.INSTANT_BANK, "Data Pipeline Usage - Q4", now.minus(10, ChronoUnit.DAYS), "SEED-PAY-04");
        Payment refundedFull = seedCaptured(customers.get(4), accounts.get(4), clearingUsd, "1850.00", Payment.PaymentMethod.CARD, "Duplicate Order Refund Scenario", now.minus(9, ChronoUnit.DAYS), "SEED-PAY-05");
        seedRefund(refundedFull, clearingUsd, "1850.00", Refund.RefundType.FULL, "Customer cancelled duplicate order", now.minus(8, ChronoUnit.DAYS));

        seedCaptured(customers.get(5), accounts.get(5), clearingUsd, "15600.00", Payment.PaymentMethod.WIRE, "Autonomous Actuator Procurement", now.minus(8, ChronoUnit.DAYS), "SEED-PAY-06");
        seedFailed(customers.get(4), accounts.get(4), "640.00", Payment.PaymentMethod.CARD, "Express Checkout Auth", now.minus(7, ChronoUnit.DAYS), "SEED-PAY-07", Payment.SimulationOutcome.TEMPORARY_FAILURE, "GATEWAY_TIMEOUT", "Simulated transient error: upstream acquirer timed out (retryable).", true);
        seedCaptured(customers.get(0), accounts.get(0), clearingUsd, "5400.00", Payment.PaymentMethod.ACH, "Cloud Compute Cluster Invoice", now.minus(6, ChronoUnit.DAYS), "SEED-PAY-08");
        Payment partialRefunded = seedCaptured(customers.get(1), accounts.get(1), clearingUsd, "7200.00", Payment.PaymentMethod.WIRE, "Cross-Border Cargo Insurance", now.minus(6, ChronoUnit.DAYS), "SEED-PAY-09");
        seedRefund(partialRefunded, clearingUsd, "1200.00", Refund.RefundType.PARTIAL, "Partial rate adjustment credit", now.minus(5, ChronoUnit.DAYS));

        seedCaptured(customers.get(2), accounts.get(2), clearingUsd, "2890.00", Payment.PaymentMethod.WALLET, "Reagent Supply Subscription", now.minus(5, ChronoUnit.DAYS), "SEED-PAY-10");
        seedFailed(customers.get(3), accounts.get(3), "920.00", Payment.PaymentMethod.CARD, "Analytics Add-on Renewal", now.minus(4, ChronoUnit.DAYS), "SEED-PAY-11", Payment.SimulationOutcome.INSUFFICIENT_FUNDS, "INSUFFICIENT_FUNDS", "Simulated decline: insufficient available funds in source account.", false);
        seedCaptured(customers.get(5), accounts.get(5), clearingUsd, "11300.00", Payment.PaymentMethod.INSTANT_BANK, "Firmware Fleet Update SLA", now.minus(4, ChronoUnit.DAYS), "SEED-PAY-12");
        seedCaptured(customers.get(0), accounts.get(0), clearingUsd, "6750.00", Payment.PaymentMethod.CARD, "Dedicated Support Retainer", now.minus(3, ChronoUnit.DAYS), "SEED-PAY-13");
        seedFailed(customers.get(2), accounts.get(2), "4100.00", Payment.PaymentMethod.ACH, "Bulk Hardware Dispatch", now.minus(3, ChronoUnit.DAYS), "SEED-PAY-14", Payment.SimulationOutcome.TEMPORARY_FAILURE, "GATEWAY_TIMEOUT", "Simulated transient error: clearing house timeout (retryable).", true);
        seedCaptured(customers.get(1), accounts.get(1), clearingUsd, "9840.00", Payment.PaymentMethod.ACH, "Port Terminal Handling Fees", now.minus(2, ChronoUnit.DAYS), "SEED-PAY-15");
        seedCaptured(customers.get(4), accounts.get(4), clearingUsd, "3560.00", Payment.PaymentMethod.WALLET, "Merchant Payout Batch #88", now.minus(2, ChronoUnit.DAYS), "SEED-PAY-16");
        seedCreated(customers.get(3), accounts.get(3), "4800.00", Payment.PaymentMethod.INSTANT_BANK, "Scheduled API Quota Top-up", now.minus(1, ChronoUnit.DAYS), "SEED-PAY-17");
        seedCaptured(customers.get(5), accounts.get(5), clearingUsd, "18900.00", Payment.PaymentMethod.WIRE, "Robotics Sensor Array Order", now.minus(1, ChronoUnit.DAYS), "SEED-PAY-18");
        seedCreated(customers.get(0), accounts.get(0), "2150.00", Payment.PaymentMethod.CARD, "Pending Verification Payment", now.minus(6, ChronoUnit.HOURS), "SEED-PAY-19");
        seedCaptured(customers.get(2), accounts.get(2), clearingUsd, "6420.00", Payment.PaymentMethod.CARD, "Sequencing Run Credits", now.minus(4, ChronoUnit.HOURS), "SEED-PAY-20");

        auditService.recordWithActor("SYSTEM", "SYSTEM", "SEED_INITIALIZED", "SYSTEM", "SIMULATION",
                "Initialized PayMesh SIMULATION environment with 6 customers, 6 accounts, 20 payments, and balanced double-entry ledger.", "INFO");

        reconciliationService.runReconciliation();
        log.info("PayMesh SIMULATION demo dataset ready.");
    }

    private void seedUsers() {
        createUserIfMissing(adminEmail, "Elena Vance", adminPassword, Role.ADMIN, "Principal Payment Architect");
        createUserIfMissing("finance@paymesh.dev", "Marcus Chen", "Finance@2026!", Role.FINANCE, "VP of Treasury Operations");
        createUserIfMissing("dev@paymesh.dev", "Aria Patel", "Developer@2026!", Role.DEVELOPER, "Senior Backend Engineer");
        createUserIfMissing("viewer@paymesh.dev", "Liam Brooks", "Viewer@2026!", Role.VIEWER, "Compliance Auditor");
    }

    private void createUserIfMissing(String email, String name, String password, Role role, String title) {
        if (userRepository.existsByEmailIgnoreCase(email)) return;
        User u = new User();
        u.setFullName(name);
        u.setEmail(email.toLowerCase());
        u.setPasswordHash(passwordEncoder.encode(password));
        u.setRole(role);
        u.setJobTitle(title);
        u.setActive(true);
        userRepository.save(u);
    }

    private Customer createCustomer(String ref, String name, String email, String company, String country, String risk) {
        Customer c = new Customer();
        c.setExternalRef(ref);
        c.setName(name);
        c.setEmail(email);
        c.setCompany(company);
        c.setCountry(country);
        c.setRiskTier(risk);
        c.setStatus(Customer.Status.ACTIVE);
        return customerRepository.save(c);
    }

    private Account createAccount(Customer customer, String number, String name, String initialBalance) {
        Account a = new Account();
        a.setAccountNumber(number);
        a.setAccountName(name);
        a.setCustomer(customer);
        a.setAccountType(Account.AccountType.CUSTOMER);
        a.setBalance(new BigDecimal(initialBalance).setScale(4, RoundingMode.HALF_UP));
        a.setCurrency("USD");
        a.setStatus(Account.Status.ACTIVE);
        a.setSystemAccount(false);
        return accountRepository.save(a);
    }

    private Payment seedCaptured(Customer c, Account src, Account clearing, String amountStr, Payment.PaymentMethod method, String desc, Instant ts, String idemKey) {
        BigDecimal amt = new BigDecimal(amountStr).setScale(4, RoundingMode.HALF_UP);
        Payment p = new Payment();
        p.setTransactionId("tx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14).toUpperCase());
        p.setIdempotencyKey(idemKey);
        p.setCustomer(c);
        p.setSourceAccount(src);
        p.setAmount(amt);
        p.setRefundedAmount(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
        p.setCurrency("USD");
        p.setPaymentMethod(method);
        p.setStatus(PaymentStatus.CAPTURED);
        p.setSimulationOutcome(Payment.SimulationOutcome.SUCCESS);
        p.setDescription(desc);
        p.setProcessedAt(ts.plusSeconds(3));
        p.setCreatedAt(ts);
        p = paymentRepository.save(p);

        src.setBalance(src.getBalance().subtract(amt));
        clearing.setBalance(clearing.getBalance().add(amt));
        accountRepository.save(src);
        accountRepository.save(clearing);

        ledgerService.postDoubleEntry(p.getTransactionId(), p.getId(), null, src, clearing, amt, "USD",
                LedgerEntry.Category.PAYMENT_CAPTURE, "Payment capture for " + p.getTransactionId() + " (" + c.getName() + ")");

        PaymentAttempt att = new PaymentAttempt();
        att.setPayment(p);
        att.setAttemptNumber(1);
        att.setOutcomeStatus(PaymentStatus.CAPTURED);
        att.setProcessorCode("CAPTURED_OK");
        att.setProcessorMessage("Payment authorized and captured in PayMesh simulation engine.");
        att.setDurationMs(54L);
        att.setCreatedAt(ts.plusSeconds(2));
        attemptRepository.save(att);

        return p;
    }

    private void seedFailed(Customer c, Account src, String amountStr, Payment.PaymentMethod method, String desc, Instant ts, String idemKey,
                            Payment.SimulationOutcome outcome, String code, String reason, boolean retryable) {
        BigDecimal amt = new BigDecimal(amountStr).setScale(4, RoundingMode.HALF_UP);
        Payment p = new Payment();
        p.setTransactionId("tx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14).toUpperCase());
        p.setIdempotencyKey(idemKey);
        p.setCustomer(c);
        p.setSourceAccount(src);
        p.setAmount(amt);
        p.setRefundedAmount(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
        p.setCurrency("USD");
        p.setPaymentMethod(method);
        p.setStatus(PaymentStatus.FAILED);
        p.setSimulationOutcome(outcome);
        p.setDescription(desc);
        p.setFailureCode(code);
        p.setFailureReason(reason);
        p.setRetryable(retryable);
        p.setRetryCount(0);
        p.setMaxRetries(3);
        p.setNextRetryAt(retryable ? Instant.now().plusSeconds(3600) : null);
        p.setCreatedAt(ts);
        p = paymentRepository.save(p);

        PaymentAttempt att = new PaymentAttempt();
        att.setPayment(p);
        att.setAttemptNumber(1);
        att.setOutcomeStatus(PaymentStatus.FAILED);
        att.setProcessorCode(code);
        att.setProcessorMessage(reason);
        att.setDurationMs(retryable ? 124L : 43L);
        att.setCreatedAt(ts.plusSeconds(2));
        attemptRepository.save(att);
    }

    private void seedCreated(Customer c, Account src, String amountStr, Payment.PaymentMethod method, String desc, Instant ts, String idemKey) {
        BigDecimal amt = new BigDecimal(amountStr).setScale(4, RoundingMode.HALF_UP);
        Payment p = new Payment();
        p.setTransactionId("tx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14).toUpperCase());
        p.setIdempotencyKey(idemKey);
        p.setCustomer(c);
        p.setSourceAccount(src);
        p.setAmount(amt);
        p.setRefundedAmount(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
        p.setCurrency("USD");
        p.setPaymentMethod(method);
        p.setStatus(PaymentStatus.CREATED);
        p.setSimulationOutcome(Payment.SimulationOutcome.SUCCESS);
        p.setDescription(desc);
        p.setCreatedAt(ts);
        paymentRepository.save(p);
    }

    private void seedRefund(Payment p, Account clearing, String amountStr, Refund.RefundType type, String reason, Instant ts) {
        BigDecimal amt = new BigDecimal(amountStr).setScale(4, RoundingMode.HALF_UP);
        Refund r = new Refund();
        r.setRefundRef("ref_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        r.setIdempotencyKey("SEED-REF-" + p.getIdempotencyKey());
        r.setPayment(p);
        r.setAmount(amt);
        r.setCurrency("USD");
        r.setRefundType(type);
        r.setStatus(Refund.Status.SUCCEEDED);
        r.setReason(reason);
        r.setProcessedAt(ts);
        r.setCreatedAt(ts);
        r = refundRepository.save(r);

        Account src = p.getSourceAccount();
        clearing.setBalance(clearing.getBalance().subtract(amt));
        src.setBalance(src.getBalance().add(amt));
        accountRepository.save(clearing);
        accountRepository.save(src);

        ledgerService.postDoubleEntry(p.getTransactionId(), p.getId(), r.getId(), clearing, src, amt, "USD",
                LedgerEntry.Category.REFUND_REVERSAL, type.name() + " refund " + r.getRefundRef() + " for " + p.getTransactionId());

        p.setRefundedAmount(p.getRefundedAmount().add(amt));
        p.setStatus(type == Refund.RefundType.FULL ? PaymentStatus.REFUNDED : PaymentStatus.PARTIALLY_REFUNDED);
        paymentRepository.save(p);
    }
}
