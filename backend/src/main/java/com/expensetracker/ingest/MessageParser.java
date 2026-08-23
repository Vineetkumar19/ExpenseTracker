package com.expensetracker.ingest;

import com.expensetracker.entity.IngestionRule;
import com.expensetracker.entity.ProcessStatus;
import com.expensetracker.entity.TransactionType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns a raw SMS/email into a candidate transaction using the configured
 * rules. Deliberately conservative: a message must clear the ignore-list AND
 * carry an explicit debit/credit word before it is allowed to become money in
 * the ledger, because a false transaction is far more annoying than a missed one.
 */
@Component
@Slf4j
public class MessageParser {

    /** Guard against catastrophic regex backtracking on unusually long bodies. */
    private static final int MAX_BODY_CHARS = 20_000;

    /**
     * How much of a message counts as its "head" for ignore-keyword matching.
     * Generous enough to cover a whole SMS and the meaningful part of a bank
     * email, short enough to exclude the legal footer that follows.
     */
    private static final int HEAD_CHARS = 600;

    /**
     * Phrases that reliably mark the start of an email's sign-off or legal
     * footer. Everything from here on is boilerplate, and it is exactly where
     * banks put the security warnings ("never share your OTP") that would
     * otherwise get a genuine transaction alert thrown away.
     */
    private static final List<String> FOOTER_MARKERS = List.of(
            "feel free to connect", "always open to help", "regards,", "best,",
            "reach us at", "digital safety tips", "talk to us", "call us at",
            "this is a system generated", "terms & conditions", "terms and conditions",
            "confidential", "unsubscribe", "copyright", "all rights reserved",
            "please do not share", "never share your", "rbi never"
    );

    /**
     * The part of a message that carries its actual intent: everything before
     * the sign-off/footer, capped so a runaway body can't be scanned in full.
     */
    private String headOf(String lowerText) {
        int cut = Math.min(lowerText.length(), HEAD_CHARS);
        for (String marker : FOOTER_MARKERS) {
            int at = lowerText.indexOf(marker);
            if (at >= 0 && at < cut) {
                cut = at;
            }
        }
        return lowerText.substring(0, cut);
    }

    public ParseOutcome parse(RawMessage message, List<IngestionRule> rules) {
        String sender = message.getSender() == null ? "" : message.getSender();
        IngestionRule rule = matchRule(sender, rules);
        if (rule == null) {
            return ParseOutcome.reject(ProcessStatus.NO_RULE_MATCH,
                    "No active " + message.getChannel() + " rule matched sender \"" + sender + "\".", null);
        }

        String body = message.getBody() == null ? "" : message.getBody();
        if (body.length() > MAX_BODY_CHARS) {
            body = body.substring(0, MAX_BODY_CHARS);
        }
        // Email subjects often carry the amount, so let them take part in matching.
        String haystack = StringUtils.hasText(message.getSubject()) ? message.getSubject() + "\n" + body : body;
        String lower = haystack.toLowerCase(Locale.ROOT);

        // Ignore keywords are matched against the HEAD of the message only.
        // Bank transaction emails carry a long legal footer ("never share your
        // password/CVV/OTP with anyone", "do not share your details") that
        // contains the very phrases we use to spot real OTP/phishing messages -
        // scanning the whole body rejected every genuine Axis and slice alert.
        // A message whose actual intent is an OTP or a promo says so up front,
        // so the opening of the message is where that signal legitimately lives.
        String ignoreHit = firstKeywordHit(headOf(lower), rule.getIgnoreKeywords());
        if (ignoreHit != null) {
            return ParseOutcome.reject(ProcessStatus.NOT_A_TRANSACTION,
                    "Looks non-transactional (matched ignore keyword \"" + ignoreHit + "\").", rule);
        }

        TransactionType type = detectType(lower, rule);
        if (type == null) {
            return ParseOutcome.reject(ProcessStatus.NOT_A_TRANSACTION,
                    "No debit or credit keyword found - not treated as a payment.", rule);
        }

        BigDecimal amount = extractAmount(haystack, rule.getAmountRegex());
        if (amount == null) {
            return ParseOutcome.reject(ProcessStatus.NO_AMOUNT,
                    "Rule \"" + rule.getName() + "\" matched, but the amount pattern found nothing.", rule);
        }
        if (amount.signum() <= 0) {
            return ParseOutcome.reject(ProcessStatus.NO_AMOUNT,
                    "Extracted a non-positive amount (" + amount.toPlainString() + ").", rule);
        }

        String merchant = extractMerchant(haystack, rule, message);
        LocalDate date = message.getReceivedAt() != null
                ? message.getReceivedAt().toLocalDate()
                : LocalDate.now();

        return ParseOutcome.builder()
                .success(true)
                .rule(rule)
                .amount(amount)
                .type(type)
                .merchant(merchant)
                .date(date)
                .build();
    }

    /** Rules may list several sender fragments, comma-separated. */
    private IngestionRule matchRule(String sender, List<IngestionRule> rules) {
        String lowerSender = sender.toLowerCase(Locale.ROOT);
        for (IngestionRule rule : rules) {
            for (String fragment : splitCsv(rule.getSenderMatch())) {
                if (!fragment.isEmpty() && lowerSender.contains(fragment)) {
                    return rule;
                }
            }
        }
        return null;
    }

    private BigDecimal extractAmount(String text, String regex) {
        if (!StringUtils.hasText(regex)) return null;
        try {
            Matcher m = Pattern.compile(regex, Pattern.CASE_INSENSITIVE).matcher(text);
            if (m.find() && m.groupCount() >= 1) {
                String raw = m.group(1);
                if (raw == null) return null;
                raw = raw.replace(",", "").trim();
                if (raw.isEmpty()) return null;
                return new BigDecimal(raw);
            }
        } catch (NumberFormatException e) {
            log.warn("Amount capture was not a number for regex {}", regex);
        } catch (Exception e) {
            log.warn("Amount regex failed: {}", regex, e);
        }
        return null;
    }

    /**
     * Filler openings that mean the pattern latched onto boilerplate rather
     * than a real payee ("credited to your slice account..."). Better to fall
     * back to the bank name than to file a transaction against "your account".
     */
    private static final List<String> FILLER_PREFIXES =
            List.of("your ", "the ", "my ", "a/c", "ac ", "account", "you ");

    /**
     * Ordinary connector words that essentially never appear inside a real
     * merchant/payee name, but do appear in footer prose like "connect with
     * us for any clarification" or "talk to us" - boilerplate that a loose
     * regex can occasionally latch onto when a bank's own template mangles
     * or truncates the real payee field. Checked as whole words so we don't
     * reject a merchant that merely contains one as a substring.
     */
    private static final List<String> PROSE_INDICATOR_WORDS =
            List.of("with", "for", "any", "us", "and", "please", "kindly", "clarification", "connect");

    private static final java.util.regex.Pattern WORD_SPLIT = java.util.regex.Pattern.compile("\\s+");

    private String extractMerchant(String text, IngestionRule rule, RawMessage message) {
        if (StringUtils.hasText(rule.getMerchantRegex())) {
            try {
                Matcher m = Pattern.compile(rule.getMerchantRegex(), Pattern.CASE_INSENSITIVE).matcher(text);
                if (m.find() && m.groupCount() >= 1) {
                    String candidate = cleanMerchant(m.group(1));
                    if (candidate != null) {
                        return candidate;
                    }
                }
            } catch (Exception e) {
                log.warn("Merchant regex failed: {}", rule.getMerchantRegex(), e);
            }
        }
        if (StringUtils.hasText(message.getSubject())) {
            return message.getSubject().replaceAll("\\s+", " ").trim();
        }
        return rule.getName();
    }

    /** Returns a usable merchant name, or null if the capture was junk. */
    private String cleanMerchant(String raw) {
        if (raw == null) return null;
        String candidate = raw.replaceAll("\\s+", " ").trim();
        // Strip trailing punctuation the pattern may have swept up.
        candidate = candidate.replaceAll("[.,;:\\-]+$", "").trim();
        // "to VPA someone@bank" - the channel word is not the payee.
        candidate = candidate.replaceAll("(?i)^(?:VPA|UPI)\\s+", "").trim();

        if (candidate.length() < 2) return null;

        String lower = candidate.toLowerCase(Locale.ROOT);
        for (String filler : FILLER_PREFIXES) {
            if (lower.startsWith(filler)) return null;
        }
        // A capture that is only digits/punctuation is a reference number.
        if (!candidate.matches(".*[A-Za-z].*")) return null;

        // Footer prose ("connect with us for any clarification") can look like
        // a valid capture when a bank's own template truncates or omits the
        // real payee field, letting the regex fall through to boilerplate
        // later in the message. Reject anything containing an everyday
        // connector word no real merchant/payee name would use.
        for (String word : WORD_SPLIT.split(lower)) {
            if (PROSE_INDICATOR_WORDS.contains(word)) return null;
        }

        return candidate;
    }

    /**
     * Debit and credit words are both searched; whichever appears earlier in the
     * text wins, so "Rs.200 debited ... available balance credited" style
     * messages classify on the leading verb rather than on keyword ordering
     * in the rule configuration.
     */
    private TransactionType detectType(String lowerText, IngestionRule rule) {
        int debitAt = firstIndexOfAny(lowerText, rule.getDebitKeywords());
        int creditAt = firstIndexOfAny(lowerText, rule.getCreditKeywords());

        if (debitAt < 0 && creditAt < 0) return null;
        if (debitAt < 0) return TransactionType.CREDIT;
        if (creditAt < 0) return TransactionType.DEBIT;
        return debitAt <= creditAt ? TransactionType.DEBIT : TransactionType.CREDIT;
    }

    private int firstIndexOfAny(String lowerText, String csv) {
        int best = -1;
        for (String keyword : splitCsv(csv)) {
            if (keyword.isEmpty()) continue;
            int at = lowerText.indexOf(keyword);
            if (at >= 0 && (best < 0 || at < best)) {
                best = at;
            }
        }
        return best;
    }

    private String firstKeywordHit(String lowerText, String csv) {
        for (String keyword : splitCsv(csv)) {
            if (!keyword.isEmpty() && lowerText.contains(keyword)) {
                return keyword;
            }
        }
        return null;
    }

    private List<String> splitCsv(String csv) {
        if (!StringUtils.hasText(csv)) return List.of();
        return java.util.Arrays.stream(csv.toLowerCase(Locale.ROOT).split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
