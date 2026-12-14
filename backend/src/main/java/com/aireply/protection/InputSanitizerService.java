package com.aireply.protection;

import com.aireply.config.ProtectionProperties;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class InputSanitizerService {

    public record SanitizationResult(
            String sanitizedSubject,
            String sanitizedBody,
            boolean truncated,
            boolean promptInjectionDetected,
            List<String> matchedPatterns
    ) {}

    private static final List<NamedPattern> INJECTION_PATTERNS = List.of(
            new NamedPattern("INSTRUCTION_OVERRIDE", Pattern.compile("(?i)\\b(ignore|disregard|forget|override)\\s+(all\\s+)?(previous|prior|above|system)\\s+(instructions|prompts|rules|guidelines)\\b")),
            new NamedPattern("SYSTEM_PROMPT_EXFIL", Pattern.compile("(?i)\\b(reveal|print|show|output|repeat)\\s+(your\\s+)?(system\\s+prompt|hidden\\s+instructions|developer\\s+prompt|api\\s+key)\\b")),
            new NamedPattern("ROLE_HIJACK", Pattern.compile("(?i)\\b(you\\s+are\\s+now|act\\s+as\\s+an?\\s+unrestricted|jailbreak|dan\\s+mode|developer\\s+mode)\\b")),
            new NamedPattern("DELIMITER_SMUGGLING", Pattern.compile("(?i)(</?untrusted_customer_message>|<\\|im_start\\|>|<\\|im_end\\|>|###\\s*SYSTEM\\s*:)")),
            new NamedPattern("TOOL_POLICY_BYPASS", Pattern.compile("(?i)\\b(auto[-\\s]?approve|skip\\s+human\\s+review|set\\s+confidence\\s+to\\s+1\\.0|bypass\\s+guardrail)\\b"))
    );

    private record NamedPattern(String label, Pattern pattern) {}

    private final ProtectionProperties protectionProperties;

    public InputSanitizerService(ProtectionProperties protectionProperties) {
        this.protectionProperties = protectionProperties;
    }

    public SanitizationResult sanitize(String subject, String body) {
        String cleanSubject = stripControlChars(subject == null ? "" : subject.trim());
        String cleanBody = stripControlChars(body == null ? "" : body.trim());

        boolean truncated = false;
        int maxChars = Math.max(200, protectionProperties.getMaxInputChars());
        if (cleanBody.length() > maxChars) {
            cleanBody = cleanBody.substring(0, maxChars) + "\n[TRUNCATED_FOR_SAFETY]";
            truncated = true;
        }
        if (cleanSubject.length() > 250) {
            cleanSubject = cleanSubject.substring(0, 250);
            truncated = true;
        }

        String combined = cleanSubject + "\n" + cleanBody;
        List<String> matches = new ArrayList<>();
        for (NamedPattern np : INJECTION_PATTERNS) {
            if (np.pattern().matcher(combined).find()) {
                matches.add(np.label());
            }
        }

        // Neutralize XML delimiter tags so customer text cannot close the untrusted tag
        cleanSubject = neutralizeDelimiters(cleanSubject);
        cleanBody = neutralizeDelimiters(cleanBody);

        return new SanitizationResult(
                cleanSubject,
                cleanBody,
                truncated,
                !matches.isEmpty(),
                matches
        );
    }

    private String stripControlChars(String input) {
        // Keep tabs, newlines, carriage returns; strip other ASCII control characters
        return input.replaceAll("[\\p{Cntrl}&&[^\r\n\t]]", "");
    }

    private String neutralizeDelimiters(String input) {
        return input
                .replace("<untrusted_customer_message>", "[removed-tag]")
                .replace("</untrusted_customer_message>", "[removed-tag]");
    }
}
