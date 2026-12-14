package com.aireply.protection;

import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class PiiRedactionService {

    public record RedactionResult(
            String redactedSubject,
            String redactedBody,
            int redactionCount,
            Set<String> detectedTypes
    ) {}

    private static final Pattern API_KEY_PATTERN = Pattern.compile("(?i)\\b(AIza[0-9A-Za-z_-]{20,}|sk-[0-9A-Za-z]{16,}|Bearer\\s+[0-9A-Za-z._-]{16,})\\b");
    private static final Pattern SSN_PATTERN = Pattern.compile("\\b\\d{3}-\\d{2}-\\d{4}\\b");
    private static final Pattern CARD_PATTERN = Pattern.compile("\\b(?:\\d[ -]*?){13,19}\\b");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b");
    private static final Pattern PHONE_PATTERN = Pattern.compile("(?:\\+?\\d{1,3}[\\s.-]?)?(?:\\(\\d{2,4}\\)|\\d{2,4})[\\s.-]?\\d{3,4}[\\s.-]?\\d{4}\\b");
    private static final Pattern IPV4_PATTERN = Pattern.compile("\\b(?:(?:25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(?:25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\b");

    public RedactionResult redact(String subject, String body, boolean enabled) {
        String safeSubject = subject == null ? "" : subject;
        String safeBody = body == null ? "" : body;

        if (!enabled) {
            return new RedactionResult(safeSubject, safeBody, 0, Set.of());
        }

        Set<String> types = new LinkedHashSet<>();
        AtomicInteger count = new AtomicInteger(0);

        String subj = redactText(safeSubject, types, count);
        String msg = redactText(safeBody, types, count);

        return new RedactionResult(subj, msg, count.get(), types);
    }

    private String redactText(String text, Set<String> types, AtomicInteger count) {
        String out = text;
        out = replacePattern(out, API_KEY_PATTERN, "API_KEY", "[REDACTED_SECRET]", types, count);
        out = replacePattern(out, SSN_PATTERN, "SSN", "[REDACTED_SSN]", types, count);
        out = replaceCardNumbers(out, types, count);
        out = replacePattern(out, EMAIL_PATTERN, "EMAIL", "[REDACTED_EMAIL]", types, count);
        out = replacePattern(out, PHONE_PATTERN, "PHONE", "[REDACTED_PHONE]", types, count);
        out = replacePattern(out, IPV4_PATTERN, "IP_ADDRESS", "[REDACTED_IP]", types, count);
        return out;
    }

    private String replacePattern(String input, Pattern pattern, String typeLabel, String replacement,
                                 Set<String> types, AtomicInteger count) {
        Matcher matcher = pattern.matcher(input);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            types.add(typeLabel);
            count.incrementAndGet();
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private String replaceCardNumbers(String input, Set<String> types, AtomicInteger count) {
        Matcher matcher = CARD_PATTERN.matcher(input);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String candidate = matcher.group();
            String digits = candidate.replaceAll("\\D", "");
            if (digits.length() >= 13 && digits.length() <= 19 && passesLuhn(digits)) {
                types.add("PAYMENT_CARD");
                count.incrementAndGet();
                matcher.appendReplacement(sb, "[REDACTED_CARD]");
            } else {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(candidate));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private boolean passesLuhn(String digits) {
        int sum = 0;
        boolean alternate = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int n = digits.charAt(i) - '0';
            if (alternate) {
                n *= 2;
                if (n > 9) n -= 9;
            }
            sum += n;
            alternate = !alternate;
        }
        return sum % 10 == 0;
    }
}
