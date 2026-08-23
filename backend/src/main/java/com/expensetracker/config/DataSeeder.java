package com.expensetracker.config;

import com.expensetracker.entity.*;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.IngestionRuleRepository;
import com.expensetracker.repository.PaymentSourceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Seeds default categories, payment sources and bank ingestion rules on first
 * run. Safe to run at every startup: it only inserts what's missing and never
 * overwrites a rule the user has edited.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private final CategoryRepository categoryRepository;
    private final PaymentSourceRepository paymentSourceRepository;
    private final IngestionRuleRepository ingestionRuleRepository;

    @Value("${app.seed.enabled:true}")
    private boolean seedEnabled;

    private static final List<String> DEBIT_CATEGORIES = List.of(
            "Food", "Groceries", "Travel", "Transport", "Shopping", "Entertainment",
            "Rent", "EMI", "Electricity", "Bills", "Wifi", "Recharge", "Health", "Subscription", "Other"
    );

    private static final List<String> CREDIT_CATEGORIES = List.of("Salary", "Income");

    private static final List<String> PAYMENT_SOURCES = List.of(
            "Google Pay", "PhonePe", "Paytm", "UPI", "Debit Card", "Credit Card", "Cash", "Bank Transfer"
    );

    /**
     * Amount pattern shared by most Indian bank alerts. Requires a currency
     * marker immediately before the number so stray digits (account tails,
     * reference numbers, dates) are never mistaken for an amount.
     */
    private static final String AMOUNT_REGEX =
            "(?:INR|Rs\\.?|RS\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)";

    /**
     * Merchant/payee capture. Handles five real-world shapes seen across
     * banks: "...to SOMEONE on 12-05-25", "...at MERCHANT", the card-swipe
     * format where the merchant follows a hh:mm:ss timestamp, the UPI
     * reference format "UPI/P2A/&lt;refnumber&gt;/PAYEE NAME" (Axis, and
     * common across many banks) where the name follows a long numeric
     * reference and a slash, and the "From&nbsp;&nbsp;PAYEE NAME" label-value
     * line used in slice's credit emails. The leading \\b matters: without
     * it, "to" matches inside words like ZOMATO and captures garbage. The
     * time-prefix branch refuses to fire when immediately followed by a
     * timezone abbreviation ("...12:26:47 IST") - some banks' emails put
     * that right before the real transaction-info line, and without this
     * guard the regex would capture "IST" itself as if it were a name. The
     * lookahead stops the capture at a reference number, date, filler word,
     * opening parenthesis (covers "to PAYEE (UPI Ref: ...)" - slice's SMS
     * format) or newline, so it can't swallow the rest of the message.
     */
    private static final String MERCHANT_REGEX =
            "(?:\\b(?:to|at|towards|VPA|From)\\s+|\\d{2}:\\d{2}:\\d{2}\\s+(?!(?:IST|UTC|GMT)\\b)|\\d{6,}/)"
            + "([A-Za-z0-9][A-Za-z0-9 .@&'_-]{2,45}?)"
            + "(?=\\s+(?:on|via|refno|ref|using|dated|thru|info|upi|avl|available|from|txn|not|a/c|ac)\\b"
            + "|\\s*[(.,;\\n]|$)";

    private record SeedRule(String name, IngestionChannel channel, String senderMatch) {}

    /**
     * SMS is the primary channel - every Indian bank sends a transaction SMS.
     * Sender ids arrive with rotating operator prefixes (AD-, JM-, VM- ...),
     * so we match on the stable middle fragment only.
     */
    private static final List<SeedRule> SEED_RULES = List.of(
            // --- SMS (priority channel) ---
            new SeedRule("SBI", IngestionChannel.SMS, "SBIUPI,SBIINB,SBIPSG,ATMSBI,CBSSBI,SBIBNK,-SBI,SBICRD"),
            new SeedRule("Axis Bank", IngestionChannel.SMS, "AXISBK,AXISBANK,AXISBL,-AXIS"),
            new SeedRule("slice", IngestionChannel.SMS, "SLICEIT,SLICES,SLICEB,-SLICE,SLCBNK"),
            new SeedRule("HDFC Bank", IngestionChannel.SMS, "HDFCBK,HDFCBN,-HDFC"),
            new SeedRule("ICICI Bank", IngestionChannel.SMS, "ICICIB,ICICIT,-ICICI"),
            new SeedRule("Kotak Bank", IngestionChannel.SMS, "KOTAKB,-KOTAK"),

            // --- Email (secondary channel) ---
            new SeedRule("SBI", IngestionChannel.EMAIL, "sbi.co.in,onlinesbi.com,alerts.sbi"),
            new SeedRule("Axis Bank", IngestionChannel.EMAIL, "axisbank.com,axis.bank.in"),
            new SeedRule("slice", IngestionChannel.EMAIL, "slice.bank.in,sliceit.com,slice.it"),
            new SeedRule("HDFC Bank", IngestionChannel.EMAIL, "hdfcbank.net,hdfcbank.com"),
            new SeedRule("ICICI Bank", IngestionChannel.EMAIL, "icicibank.com"),
            new SeedRule("Kotak Bank", IngestionChannel.EMAIL, "kotak.com")
    );

    @Override
    @Transactional
    public void run(String... args) {
        if (!seedEnabled) return;

        for (String name : DEBIT_CATEGORIES) {
            categoryRepository.findByNameIgnoreCase(name).orElseGet(() ->
                    categoryRepository.save(Category.builder()
                            .name(name).type(CategoryType.DEBIT).active(true).build()));
        }
        for (String name : CREDIT_CATEGORIES) {
            categoryRepository.findByNameIgnoreCase(name).orElseGet(() ->
                    categoryRepository.save(Category.builder()
                            .name(name).type(CategoryType.CREDIT).active(true).build()));
        }
        for (String name : PAYMENT_SOURCES) {
            paymentSourceRepository.findByNameIgnoreCase(name).orElseGet(() ->
                    paymentSourceRepository.save(PaymentSource.builder()
                            .name(name).active(true).build()));
        }

        int added = 0;
        for (SeedRule seed : SEED_RULES) {
            if (ingestionRuleRepository.findByNameIgnoreCaseAndChannel(seed.name(), seed.channel()).isEmpty()) {
                ingestionRuleRepository.save(IngestionRule.builder()
                        .name(seed.name())
                        .channel(seed.channel())
                        .senderMatch(seed.senderMatch())
                        .amountRegex(AMOUNT_REGEX)
                        .merchantRegex(MERCHANT_REGEX)
                        .active(true)
                        .seeded(true)
                        .build());
                added++;
            }
        }
        if (added > 0) {
            log.info("Seeded {} ingestion rule(s). Bank message formats vary - check the Auto-Import "
                    + "activity log and tune a rule's pattern if something isn't matching.", added);
        }
    }
}
