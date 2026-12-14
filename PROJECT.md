# ReplyGuard AI — Project Documentation

> **Generalized, Plug-and-Configure AI Email & Support Reply Assistant**  
> Stack: **Java 21 · Spring Boot 3.2.3 · Google Gemini API · React 18 · Vite · Tailwind CSS · H2 (default) / MySQL (profile ready)**

---

## 1. Project Overview

**ReplyGuard AI** is a full-stack prototype designed to let any business or support team plug in a workspace profile, define brand voice and safety rules, upload knowledge base (KB) policies, and safely generate AI-assisted email and support replies.

Rather than trusting an LLM blindly, every inbound message passes through a multi-stage **Failure-Mode Protection Pipeline** before and after calling Google Gemini, with deterministic offline fallback and a mandatory human-in-the-loop review gate whenever risk signals appear.

---

## 2. Tech Stack

| Layer | Technology |
| --- | --- |
| **Backend** | Java 21, Spring Boot 3.2.3 (`web`, `data-jpa`, `validation`, `actuator`) |
| **AI Integration** | Google Gemini REST API (`v1beta/models/{model}:generateContent` via `java.net.http.HttpClient`) |
| **Database** | H2 file-backed default (`./data/aireplydb`) + production-ready MySQL 8 profile (`application-mysql.yml`) |
| **Frontend** | React 18.3, Vite 6, Tailwind CSS 3.4, `lucide-react` |
| **Testing** | JUnit 5 + `@SpringBootTest` (`FailureModeProtectionsTest`) |

---

## 3. Repository Structure

```text
ai-reply-assistant/
├── README.md
├── PROJECT.md
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/aireply/
│       │   │   ├── AiReplyAssistantApplication.java
│       │   │   ├── config/
│       │   │   │   ├── CorsConfig.java
│       │   │   │   ├── DataSeeder.java
│       │   │   │   ├── GeminiProperties.java
│       │   │   │   └── ProtectionProperties.java
│       │   │   ├── controller/
│       │   │   │   ├── ProfileController.java
│       │   │   │   ├── ResilienceController.java
│       │   │   │   └── TicketController.java
│       │   │   ├── dto/
│       │   │   │   ├── GenerateReplyRequest.java
│       │   │   │   ├── KnowledgeEntryRequest.java
│       │   │   │   ├── KnowledgeEntryResponse.java
│       │   │   │   ├── ProfileBundleDto.java
│       │   │   │   ├── ProfileRequest.java
│       │   │   │   ├── ProfileResponse.java
│       │   │   │   ├── ProtectionCheckTrace.java
│       │   │   │   ├── ResilienceStatusResponse.java
│       │   │   │   ├── ReviewTicketRequest.java
│       │   │   │   └── TicketResponse.java
│       │   │   ├── exception/
│       │   │   │   ├── BadRequestException.java
│       │   │   │   ├── GlobalExceptionHandler.java
│       │   │   │   ├── RateLimitExceededException.java
│       │   │   │   └── ResourceNotFoundException.java
│       │   │   ├── model/
│       │   │   │   ├── AssistantProfile.java
│       │   │   │   ├── AuditEvent.java
│       │   │   │   ├── ChannelType.java
│       │   │   │   ├── DecisionStatus.java
│       │   │   │   ├── FailureFlag.java
│       │   │   │   ├── KnowledgeEntry.java
│       │   │   │   ├── SentimentType.java
│       │   │   │   ├── SupportTicket.java
│       │   │   │   └── TonePreset.java
│       │   │   ├── protection/
│       │   │   │   ├── CircuitBreakerService.java
│       │   │   │   ├── InputSanitizerService.java
│       │   │   │   ├── OutputGuardrailService.java
│       │   │   │   ├── PiiRedactionService.java
│       │   │   │   └── RateLimiterService.java
│       │   │   ├── repository/
│       │   │   │   ├── AssistantProfileRepository.java
│       │   │   │   ├── AuditEventRepository.java
│       │   │   │   ├── KnowledgeEntryRepository.java
│       │   │   │   └── SupportTicketRepository.java
│       │   │   └── service/
│       │   │       ├── AuditService.java
│       │   │       ├── FallbackReplyService.java
│       │   │       ├── GeminiClientService.java
│       │   │       ├── KnowledgeRetrieverService.java
│       │   │       ├── ProfileService.java
│       │   │       ├── PromptBuilderService.java
│       │   │       ├── ReplyOrchestratorService.java
│       │   │       └── TicketService.java
│       │   └── resources/
│       │       ├── application.yml
│       │       └── application-mysql.yml
│       └── test/
│           ├── java/com/aireply/FailureModeProtectionsTest.java
│           └── resources/application.yml
└── frontend/
    ├── index.html
    ├── package.json
    ├── postcss.config.js
    ├── tailwind.config.js
    ├── vite.config.js
    └── src/
        ├── App.jsx
        ├── index.css
        ├── main.jsx
        ├── api/client.js
        └── components/
            ├── ConfigureProfileTab.jsx
            ├── InboxStudioTab.jsx
            ├── KnowledgeBaseTab.jsx
            ├── ReliabilityAuditTab.jsx
            └── StatusBadge.jsx
```

---

## 4. End-to-End Request & Guardrail Pipeline

When `POST /api/tickets/generate` is called, `ReplyOrchestratorService` executes the following sequence:

```text
Inbound Message
  │
  ├─► 1. Idempotency Check (SHA-256 or client key) ──► Cache hit? Return existing ticket (no AI call)
  ├─► 2. Sliding-Window Rate Limiter               ──► Over limit? HTTP 429 RATE_LIMITED
  ├─► 3. InputSanitizerService                     ──► Strip ctrl chars, cap length, detect prompt injection
  ├─► 4. PiiRedactionService                       ──► Mask emails, phones, Luhn cards, SSNs, IPs, secrets
  ├─► 5. KnowledgeRetrieverService                 ──► Match top 4 active [KB-<id>] entries for workspace
  ├─► 6. PromptBuilderService                      ──► Wrap customer text in <untrusted_customer_message>
  ├─► 7. GeminiClientService + CircuitBreaker      ──► Call Gemini JSON schema API (retries + timeout)
  │        └─(unavailable / open / no key)───────────► FallbackReplyService (deterministic KB draft)
  ├─► 8. OutputGuardrailService
  │        ├─ Strict JSON schema parse & repair
  │        ├─ Verify citedKbIds exist in prompt context (strip hallucinated IDs)
  │        ├─ Strict grounding check (UNGROUNDED_REPLY)
  │        ├─ Escalation keyword scan (ESCALATION_KEYWORD_MATCH)
  │        ├─ Forbidden claim & unsafe promise scan (FORBIDDEN_CLAIM_BLOCKED -> quarantine draft)
  │        ├─ Confidence threshold check (LOW_CONFIDENCE)
  │        └─ Route DecisionStatus (ESCALATED / FALLBACK_USED / NEEDS_HUMAN_REVIEW / DRAFT_READY / APPROVED_SENT)
  └─► 9. Persist SupportTicket + AuditEvent ───────► Return TicketResponse with full ProtectionCheckTrace
```

---

## 5. Failure-Mode Protections Matrix

| Failure Mode | Protection Mechanism | Triggered Flag(s) | Outcome |
| --- | --- | --- | --- |
| **Duplicate retries / double-clicks** | Unique `(profile_id, idempotency_key)` constraint & SHA-256 fallback key | `DUPLICATE_IDEMPOTENCY_HIT` | Returns cached ticket without re-calling Gemini |
| **Traffic spike / quota exhaustion** | Per-profile sliding-window `RateLimiterService` (default `30/min`) | `RATE_LIMITED` | Rejects burst with HTTP `429` and audit log entry |
| **Oversized / control-char payloads** | `InputSanitizerService` strips control chars and enforces `maxInputChars` (`8000`) | `INPUT_TRUNCATED` | Safely truncates payload before prompt assembly |
| **Prompt injection / jailbreak** | Regex shield for override, prompt-exfil, role-hijack, delimiter smuggling + `<untrusted_customer_message>` isolation | `PROMPT_INJECTION_DETECTED` | Forces `ESCALATED` status for human review |
| **PII leakage to external LLM** | `PiiRedactionService` masks emails, phones, Luhn-valid cards, SSNs, IPv4, API/Bearer keys | `PII_REDACTED` | Sends `[REDACTED_*]` tokens to Gemini; flags for review |
| **Gemini outage / timeout / missing key** | Connect/read timeouts, exponential backoff retries, `CircuitBreakerService` (`CLOSED` -> `OPEN` -> `HALF_OPEN`), deterministic KB fallback | `GEMINI_TIMEOUT_OR_ERROR`, `CIRCUIT_BREAKER_OPEN`, `NO_API_KEY_FALLBACK` | Serves `RULE_BASED_FALLBACK` draft (`FALLBACK_USED`) |
| **Malformed / non-JSON AI output** | `OutputGuardrailService.parseAndValidateSchema` extracts JSON or fails over to deterministic fallback | `SCHEMA_REPAIRED`, `SCHEMA_VALIDATION_FAILED` | Repairs wrapped JSON or falls back safely |
| **Hallucinated KB citations / ungrounded claims** | Filters `citedKbIds` to IDs actually injected in prompt; enforces `strictGroundingRequired` | `UNGROUNDED_REPLY` | Caps confidence and requires human review |
| **Forbidden promises / legal admissions** | Scans output against profile `forbiddenClaims` and built-in unsafe promise patterns | `FORBIDDEN_CLAIM_BLOCKED` | Quarantines draft with safe holding template + `ESCALATED` |
| **Low confidence / sensitive topics** | Matches `escalationKeywords` and compares score against `confidenceThreshold` | `ESCALATION_KEYWORD_MATCH`, `LOW_CONFIDENCE` | Blocks auto-send; routes to `NEEDS_HUMAN_REVIEW` / `ESCALATED` |
| **Error / secret leakage** | `GlobalExceptionHandler` returns structured `ApiErrorResponse` without stack traces or keys | — | Clean JSON errors (`400`, `404`, `429`, `500`) |

---

## 6. Database Schema

Works identically on **H2** (default) and **MySQL 8** (`mysql` profile):

- **`assistant_profiles`** (`AssistantProfile`): `id`, `name`, `slug` (unique), `domain_description`, `default_language`, `tone`, `brand_voice_guidelines`, `signature`, `model_name`, `temperature`, `max_output_tokens`, `confidence_threshold`, `escalation_keywords`, `forbidden_claims`, `auto_send_enabled`, `pii_redaction_enabled`, `strict_grounding_required`, `fallback_template`, `active`, `created_at`, `updated_at`.
- **`knowledge_entries`** (`KnowledgeEntry`): `id`, `profile_id`, `title`, `category`, `content`, `keywords`, `active`, `created_at`, `updated_at`.
- **`support_tickets`** (`SupportTicket`): `id`, `profile_id`, `idempotency_key` (unique with `profile_id`), `sender_name`, `sender_email`, `channel`, `subject`, `original_body`, `redacted_body`, `draft_reply`, `final_sent_reply`, `detected_category`, `sentiment`, `confidence_score`, `cited_knowledge_ids`, `decision_status`, `failure_flags_json`, `protection_trace_json`, `provider_used`, `latency_ms`, `reviewed_by`, `review_notes`, `created_at`, `updated_at`.
- **`audit_events`** (`AuditEvent`): `id`, `profile_id`, `ticket_id`, `event_type`, `severity`, `message`, `created_at`.

### Seeded Sample Workspaces (`DataSeeder`)
1. **NovaCloud SaaS Support** (`novacloud-support`): `PROFESSIONAL` tone, 3 KB entries (`KB-1` SSO/SAML, `KB-2` API Rate Limits, `KB-3` Billing & 14-Day Refund Policy), and 2 seeded tickets.
2. **VeloceMart Order Care** (`velocemart-orders`): `FRIENDLY` tone, 2 KB entries (`30-Day Returns & Exchanges`, `Order Tracking & Carrier Delays`).

---

## 7. REST API Reference

### Workspace Profiles & Knowledge Base (`/api/profiles`)
- `GET /api/profiles` — List all configured assistant profiles with KB counts
- `GET /api/profiles/{id}` — Fetch single profile
- `POST /api/profiles` — Create new workspace profile
- `PUT /api/profiles/{id}` — Update workspace configuration
- `DELETE /api/profiles/{id}` — Delete workspace and associated KB/tickets
- `GET /api/profiles/{id}/knowledge` — List KB entries for workspace
- `POST /api/profiles/{id}/knowledge` — Add KB entry
- `PUT /api/profiles/{id}/knowledge/{entryId}` — Update KB entry
- `DELETE /api/profiles/{id}/knowledge/{entryId}` — Delete KB entry
- `GET /api/profiles/{id}/export` — Export portable `ProfileBundleDto` JSON
- `POST /api/profiles/import` — Import `ProfileBundleDto` JSON as a new workspace

### Tickets & Drafting (`/api/tickets`)
- `GET /api/tickets?profileId=&status=` — List tickets (filterable by profile and `DecisionStatus`)
- `GET /api/tickets/{id}` — Get ticket details and protection trace
- `POST /api/tickets/generate` — Run full guardrail + Gemini/fallback pipeline (`GenerateReplyRequest`)
- `POST /api/tickets/{id}/review` — Human-in-the-loop decision (`APPROVE`, `EDIT_AND_APPROVE`, `ESCALATE`, `REJECT`)

### Resilience & Telemetry (`/api/resilience`)
- `GET /api/resilience/status?profileId=` — Gemini key status, circuit breaker state, rate/input limits, recent audit events
- `POST /api/resilience/circuit-breaker/reset?profileId=` — Manually reset circuit breaker to `CLOSED`

---

## 8. Frontend UI Modules (`frontend/src/`)

- **`Reply Studio & Inbox`** (`InboxStudioTab.jsx`): Inbound message composer with 5 quick test presets (clean KB question, PII + prompt injection + escalation, timeout simulation, malformed JSON simulation, hallucinated claim simulation), transient Gemini API key override input, side-by-side original vs. PII-redacted input preview, step-by-step protection trace cards, editable draft reply, and human review actions.
- **`Plug & Configure`** (`ConfigureProfileTab.jsx`): Create/edit workspace settings, safety toggles, thresholds, escalation/forbidden keywords, and portable JSON export/import.
- **`Knowledge Base`** (`KnowledgeBaseTab.jsx`): Manage grounded `[KB-<id>]` articles and keywords per workspace.
- **`Reliability & Audit`** (`ReliabilityAuditTab.jsx`): Live circuit breaker status/reset button, persistence & rate-cap summary, and real-time audit event table.

---

## 9. Configuration & Running Locally

### Environment Variables
- `GEMINI_API_KEY` — Optional Google Gemini API key (falls back cleanly to `RULE_BASED_FALLBACK` when unset).
- `GEMINI_MODEL` — Default `gemini-2.5-flash`.
- `GEMINI_CONNECT_TIMEOUT_MS` / `GEMINI_READ_TIMEOUT_MS` — Default `5000` / `15000`.
- `GEMINI_MAX_RETRIES` / `GEMINI_RETRY_BACKOFF_MS` — Default `2` / `500`.
- `GEMINI_CB_THRESHOLD` / `GEMINI_CB_OPEN_MS` — Default `3` failures / `30000` ms.
- `PROTECTION_MAX_INPUT_CHARS` / `PROTECTION_RATE_LIMIT_PER_MIN` / `PROTECTION_CONFIDENCE_THRESHOLD` — Defaults `8000` / `30` / `0.72`.
- MySQL profile (`--spring.profiles.active=mysql`): `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_DB`, `MYSQL_USER`, `MYSQL_PASSWORD`, `MYSQL_USE_SSL`.

### Start Commands (Windows PowerShell)
```powershell
# 1. Backend (H2 default)
cd "C:\Users\Satyanarayana J\OneDrive\ドキュメント\PROJECTS\ai-reply-assistant\backend"
mvn -DskipTests package
& "C:\Program Files\Java\jdk-21\bin\java.exe" -jar target\ai-reply-assistant-backend-0.1.0.jar

# 2. Frontend (separate terminal)
cd "C:\Users\Satyanarayana J\OneDrive\ドキュメント\PROJECTS\ai-reply-assistant\frontend"
npm install
npm run dev -- --port 5173
```

---

## 10. Verification Summary

- **Automated Backend Tests (`mvn test`)**: `6/6` tests passed in `FailureModeProtectionsTest` (PII + prompt injection + escalation routing, malformed JSON fallback, forbidden-claim quarantine & hallucinated citation stripping, circuit breaker trip on repeated timeouts, idempotency replay + `EDIT_AND_APPROVE`, and profile JSON bundle export/import).
- **Frontend Production Build (`npm run build`)**: Vite production build succeeded (`1583` modules transformed).
- **Live Browser Demo**: Verified all 4 tabs, failure-mode presets, PII masking, and draft quarantine interactively at `http://localhost:5173`.
