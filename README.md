# ReplyGuard AI — Plug-and-Configure AI Email & Support Reply Assistant

A generalized, plug-and-configure AI Email & Support Reply Assistant prototype built with **Java 21 + Spring Boot 3 + Google Gemini API + React + Tailwind CSS**, using **H2** by default with a production-ready **MySQL** Spring profile.

## Key Capabilities

### 1. Plug-and-Configure Workspaces
- **Multi-Workspace Profiles** (`AssistantProfile`): Configure brand name, slug, domain description, target language, tone preset (`PROFESSIONAL`, `FRIENDLY`, `EMPATHETIC`, `CONCISE`, `FORMAL`), voice guidelines, and email signature without code changes.
- **Knowledge Base & Policy Grounding** (`KnowledgeEntry`): Add/edit/toggle policy & FAQ snippets (`[KB-<id>]`) per workspace. Relevant snippets are retrieved and injected into the Gemini prompt for verifiable citations.
- **Portable JSON Export / Import**: Export an entire workspace profile + KB bundle as JSON (`GET /api/profiles/{id}/export`) and import it anywhere (`POST /api/profiles/import`).

### 2. Built-In Failure-Mode Protections
1. **Input Length Cap & Sanitization**: Strips control characters, caps oversized payloads (`PROTECTION_MAX_INPUT_CHARS`), and neutralizes XML delimiter smuggling (`<untrusted_customer_message>`).
2. **Prompt Injection Shield**: Detects instruction-override, system-prompt exfiltration, role-hijack, and guardrail-bypass patterns (`PROMPT_INJECTION_DETECTED`), forcing `ESCALATED` human review.
3. **PII Detection & Redaction**: Masks emails, phone numbers, Luhn-validated payment card numbers, SSNs, IPv4 addresses, and API keys/Bearer tokens before calling Gemini (`PII_REDACTED`).
4. **Gemini API Resilience (Timeouts, Retries, Circuit Breaker & Fallback)**: Bounded connect/read timeouts, exponential backoff retries on transient `429`/`5xx`/network errors, and a `CLOSED -> OPEN -> HALF_OPEN` circuit breaker. When Gemini is unavailable or no key is set, degrades cleanly to a deterministic KB-grounded fallback (`RULE_BASED_FALLBACK`).
5. **Strict Structured JSON Schema Validation & Repair**: Enforces Gemini `responseSchema` JSON output, repairs wrapped markdown JSON (`SCHEMA_REPAIRED`), or falls back safely (`SCHEMA_VALIDATION_FAILED`).
6. **Citation Verification & Grounding Gate**: Strips hallucinated KB IDs not present in the prompt context and flags `UNGROUNDED_REPLY` when strict grounding is enabled.
7. **Forbidden-Claim & Escalation Policy Gate**: Blocks configured forbidden claims and unsafe legal/financial/security promises (`FORBIDDEN_CLAIM_BLOCKED`, quarantining the draft), and escalates configured keywords (`ESCALATION_KEYWORD_MATCH`).
8. **Confidence Threshold & Human-in-the-Loop Gate**: Routes drafts below `confidenceThreshold` (`LOW_CONFIDENCE`) or carrying risk flags to `NEEDS_HUMAN_REVIEW` / `ESCALATED` for explicit human approval, editing, or rejection.
9. **Idempotency & Rate Limiting**: Deduplicates repeated ticket/email submissions via `idempotencyKey` (`DUPLICATE_IDEMPOTENCY_HIT`) and caps per-workspace request bursts (`RATE_LIMITED`, HTTP 429).
10. **Audit Trail & Safe Error Envelope**: Logs all guardrail triggers, circuit breaker trips, and human reviews (`AuditEvent`), while `GlobalExceptionHandler` prevents stack-trace or key leaks.

---

## Running Locally

### 1. Backend (Spring Boot — H2 Default)
```powershell
cd backend
# Optional: set live Gemini API key (works in deterministic fallback mode even without it)
$env:GEMINI_API_KEY="your-gemini-api-key"
mvn spring-boot:run
```
- API runs at `http://localhost:8080`
- H2 Console available at `http://localhost:8080/h2-console` (`jdbc:h2:file:./data/aireplydb`, user `sa`, blank password)

### 2. Backend with MySQL Profile
Create or point to a MySQL 8 instance and start with the `mysql` profile:
```powershell
cd backend
$env:MYSQL_HOST="localhost"
$env:MYSQL_PORT="3306"
$env:MYSQL_DB="ai_reply_assistant"
$env:MYSQL_USER="root"
$env:MYSQL_PASSWORD="your-password"
$env:GEMINI_API_KEY="your-gemini-api-key"
mvn spring-boot:run "-Dspring-boot.run.profiles=mysql"
```

### 3. Frontend (React + Vite + Tailwind)
```powershell
cd frontend
npm install
npm run dev
```
- UI runs at `http://localhost:5173` (proxies `/api` to `http://localhost:8080`).

### 4. Running Automated Tests
```powershell
cd backend
mvn test
```
