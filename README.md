# ReplyGuard AI

> A generalized, plug-and-configure AI Email & Support Reply Assistant built with Java, Spring Boot, Google Gemini API, React, and Tailwind CSS — engineered with end-to-end LLM failure-mode protections.

## 1. Overview

**ReplyGuard AI** is a full-stack customer email and support reply assistant that allows any business or support team to plug in a workspace profile, define brand voice and safety guardrails, manage grounded Knowledge Base (KB) policies, and generate safe, reviewable draft replies.

- **What is the project?** A multi-workspace AI support drafting platform with built-in pre-LLM and post-LLM safety, resilience, and human-in-the-loop controls.
- **What problem does it solve?** Prevents common production LLM failures—such as PII leakage, prompt-injection hijacking, hallucinated claims/citations, malformed JSON outputs, duplicate ticket processing, and outages when external AI APIs fail.
- **Who are the target users?** Customer support teams, SaaS/e-commerce operations engineers, and developers building safe, configurable AI-assisted reply workflows.

## 2. Problem Statement

- **Hardcoded & brittle AI assistants:** Most support AI prototypes are tightly coupled to a single business, tone, or prompt rather than being plug-and-configure across teams.
- **Unsafe or ungrounded LLM outputs:** Raw LLM responses can leak sensitive customer PII, fall for prompt-injection attacks inside customer emails, fabricate policies/citations, or make unauthorized financial/legal promises.
- **API & runtime unreliability:** External LLM APIs can time out, return malformed JSON, hit rate limits, or fail altogether—and repeated retries can trigger duplicate replies if idempotency is missing.

## 3. Solution

- **Plug-and-configure workspace profiles:** Configure business domain, tone preset (`PROFESSIONAL`, `FRIENDLY`, `EMPATHETIC`, `CONCISE`, `FORMAL`), language, Gemini parameters, escalation keywords, forbidden claims, confidence thresholds, and portable JSON export/import via UI or REST API.
- **Defense-in-depth failure-mode pipeline:** Every inbound message passes through idempotency deduplication, sliding-window rate limiting, input sanitization/prompt-injection shielding, PII redaction, KB retrieval, bounded Gemini retries + circuit breaker (with deterministic KB fallback), strict JSON schema validation, citation verification, forbidden-claim quarantine, and confidence gating.
- **Human-in-the-loop approval & auditability:** Risky or low-confidence drafts are automatically routed to `NEEDS_HUMAN_REVIEW` or `ESCALATED` for agent review (`APPROVE`, `EDIT_AND_APPROVE`, `ESCALATE`, `REJECT`), with every check and action recorded in `audit_events`.

## 4. Key Features

- **Multi-Workspace Plug & Configure:** Create, edit, export, and import complete workspace configurations and KB bundles (`ProfileBundleDto`) with zero code changes.
- **Knowledge Base Grounding & Citation Verification:** Manage `[KB-<id>]` policy/FAQ entries per workspace; unverified or hallucinated KB IDs in AI output are automatically stripped.
- **10+ Built-In Failure-Mode Protections:**
  - Idempotency deduplication (`DUPLICATE_IDEMPOTENCY_HIT`)
  - Per-workspace sliding-window rate limiting (`RATE_LIMITED`, HTTP `429`)
  - Input length cap & control-character sanitization (`INPUT_TRUNCATED`)
  - Prompt-injection & delimiter-smuggling shield (`PROMPT_INJECTION_DETECTED`)
  - PII detection & masking for emails, phones, Luhn-valid cards, SSNs, IPv4, and API keys (`PII_REDACTED`)
  - Gemini timeouts, exponential backoff retries, circuit breaker (`CLOSED` -> `OPEN` -> `HALF_OPEN`), and deterministic KB fallback (`RULE_BASED_FALLBACK`)
  - Strict JSON schema validation & repair (`SCHEMA_REPAIRED`, `SCHEMA_VALIDATION_FAILED`)
  - Forbidden-claim quarantine & escalation keyword routing (`FORBIDDEN_CLAIM_BLOCKED`, `ESCALATION_KEYWORD_MATCH`)
  - Confidence threshold gate & draft-only human-in-the-loop review (`LOW_CONFIDENCE`)
- **Interactive Simulator & Audit Monitor:** Test clean queries and simulated failures (`TIMEOUT`, `MALFORMED_JSON`, `HALLUCINATED_CLAIM`, `FORCE_OFFLINE_FALLBACK`) side-by-side with original vs. redacted prompts and a live audit event stream.

## 5. Tech Stack

| Category | Technologies |
|---|---|
| Frontend | React 18, Vite 6, Tailwind CSS 3, Lucide React |
| Backend | Java 21, Spring Boot 3.2.3 (Web, Data JPA, Validation, Actuator) |
| AI | Google Gemini REST API (`generateContent` with `responseSchema`) |
| Database | H2 (default local file DB) & MySQL 8 (`mysql` Spring profile ready) |
| Tools | Maven, npm, Git, GitHub, JUnit 5 |

## 6. System Architecture

```text
┌───────────────────────────┐        HTTP / JSON (/api/*)        ┌─────────────────────────────────────┐
│   React + Tailwind UI     │ ─────────────────────────────────► │      Spring Boot REST Controllers    │
│   (http://localhost:5173) │ ◄───────────────────────────────── │  Profile · Ticket · Resilience APIs  │
└───────────────────────────┘                                    └──────────────────┬──────────────────┘
                                                                                    │
                                                                                    ▼
┌───────────────────────────────────────────────────────────────────────────────────────────────────────┐
│                               ReplyOrchestratorService & Protection Pipeline                          │
│                                                                                                       │
│  Idempotency & Rate Limit ─► Input Sanitizer & Injection Shield ─► PII Redactor ─► KB Retriever       │
│                                                                                       │               │
│  Human Review Gate ◄─ Output Guardrails (Schema, Grounding, Claims, Confidence) ◄─────┤               │
│                                                                                       ▼               │
│                                                      GeminiClientService + CircuitBreaker             │
│                                                      (Timeout/Retries ──► FallbackReplyService)       │
└───────────────────────────────────────────────────┬───────────────────────────────────────────────────┘
                                                    │ Spring Data JPA
                                                    ▼
                                    ┌───────────────────────────────┐
                                    │   H2 (Default) / MySQL 8 DB   │
                                    │ Profiles · KB · Tickets · Audit│
                                    └───────────────────────────────┘
```

## 7. Project Structure

```text
replyguard-ai/
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/aireply/
│       │   ├── AiReplyAssistantApplication.java
│       │   ├── config/          # CORS, DataSeeder, Gemini & Protection properties
│       │   ├── controller/      # ProfileController, TicketController, ResilienceController
│       │   ├── dto/             # Request/Response records & ProtectionCheckTrace
│       │   ├── exception/       # GlobalExceptionHandler & custom exceptions
│       │   ├── model/           # JPA entities & enums (DecisionStatus, FailureFlag, etc.)
│       │   ├── protection/      # Sanitizer, PII, RateLimiter, CircuitBreaker, OutputGuardrails
│       │   ├── repository/      # Spring Data JPA repositories
│       │   └── service/         # Orchestrator, GeminiClient, Fallback, KBRetriever, PromptBuilder
│       ├── main/resources/
│       │   ├── application.yml        # H2 default configuration
│       │   └── application-mysql.yml  # MySQL 8 profile configuration
│       └── test/
│           ├── java/com/aireply/FailureModeProtectionsTest.java
│           └── resources/application.yml
├── frontend/
│   ├── package.json
│   ├── vite.config.js
│   ├── tailwind.config.js
│   └── src/
│       ├── App.jsx
│       ├── api/client.js
│       └── components/          # InboxStudioTab, ConfigureProfileTab, KnowledgeBaseTab, ReliabilityAuditTab
├── PROJECT.md
└── README.md
```

## 8. Installation & Setup

### Prerequisites
- Java 21 (JDK 21+)
- Apache Maven 3.9+
- Node.js 18+ and npm
- MySQL 8+ *(optional; H2 runs out-of-the-box by default)*

### Clone Repository

```bash
git clone https://github.com/SATYANARAYANA-J/replyguard-ai.git
cd replyguard-ai
```

### Backend Setup

**Option A — Default H2 Database (Zero external DB setup):**

```bash
cd backend
mvn clean test
mvn -DskipTests package
java -jar target/ai-reply-assistant-backend-0.1.0.jar
```

**Option B — MySQL Profile:**

```bash
cd backend
mvn -DskipTests package
java -jar target/ai-reply-assistant-backend-0.1.0.jar --spring.profiles.active=mysql
```

- Backend API runs at `http://localhost:8080`
- H2 Console (default profile): `http://localhost:8080/h2-console` (`jdbc:h2:file:./data/aireplydb`, user `sa`, blank password)

### Frontend Setup

```bash
cd frontend
npm install
npm run dev -- --port 5173
```

- Frontend UI runs at `http://localhost:5173` (proxies `/api` requests to `http://localhost:8080`).

## 9. Environment Variables

Configure optional AI and database environment variables as needed (the app runs in deterministic KB fallback mode even if `GEMINI_API_KEY` is unset):

```env
# Google Gemini API (optional for offline fallback mode; required for live Gemini calls)
GEMINI_API_KEY=your_gemini_api_key_here
GEMINI_MODEL=gemini-2.5-flash
GEMINI_CONNECT_TIMEOUT_MS=5000
GEMINI_READ_TIMEOUT_MS=15000
GEMINI_MAX_RETRIES=2
GEMINI_CB_THRESHOLD=3
GEMINI_CB_OPEN_MS=30000

# Guardrail Limits
PROTECTION_MAX_INPUT_CHARS=8000
PROTECTION_RATE_LIMIT_PER_MIN=30
PROTECTION_CONFIDENCE_THRESHOLD=0.72

# MySQL Profile (only required when running with --spring.profiles.active=mysql)
MYSQL_HOST=localhost
MYSQL_PORT=3306
MYSQL_DB=ai_reply_assistant
MYSQL_USER=root
MYSQL_PASSWORD=your_mysql_password
MYSQL_USE_SSL=false
```

## 10. API Documentation

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/profiles` | List all configured workspace profiles |
| `GET` | `/api/profiles/{id}` | Get a workspace profile by ID |
| `POST` | `/api/profiles` | Create a new workspace profile |
| `PUT` | `/api/profiles/{id}` | Update workspace configuration |
| `DELETE` | `/api/profiles/{id}` | Delete a workspace and its KB/tickets |
| `GET` | `/api/profiles/{id}/knowledge` | List KB entries for a workspace |
| `POST` | `/api/profiles/{id}/knowledge` | Add a KB entry |
| `PUT` | `/api/profiles/{id}/knowledge/{entryId}` | Update a KB entry |
| `DELETE` | `/api/profiles/{id}/knowledge/{entryId}` | Delete a KB entry |
| `GET` | `/api/profiles/{id}/export` | Export workspace profile + KB bundle JSON |
| `POST` | `/api/profiles/import` | Import a workspace bundle JSON |
| `GET` | `/api/tickets` | List processed tickets (`profileId`, `status` filters) |
| `GET` | `/api/tickets/{id}` | Get ticket details and protection trace |
| `POST` | `/api/tickets/generate` | Run full guardrail + Gemini/fallback reply pipeline |
| `POST` | `/api/tickets/{id}/review` | Submit human review (`APPROVE`, `EDIT_AND_APPROVE`, `ESCALATE`, `REJECT`) |
| `GET` | `/api/resilience/status` | View Gemini key status, circuit breaker state, and audit logs |
| `POST` | `/api/resilience/circuit-breaker/reset` | Manually reset the circuit breaker to `CLOSED` |

## 11. Screenshots

<!-- Add application screenshots here (e.g., screenshots/reply-studio.png, screenshots/plug-and-configure.png) -->
- **Reply Studio & Inbox**: Inbound message simulator, failure-mode test presets, PII-redacted input diff, protection pipeline trace, and human-in-the-loop draft editor.
- **Plug & Configure**: Multi-workspace persona, tone, threshold, escalation keyword, forbidden claim, and JSON bundle export/import editor.
- **Knowledge Base**: Grounded `[KB-<id>]` policy and FAQ manager.
- **Reliability & Audit**: Live Gemini circuit breaker status/reset and audit telemetry table.

## 12. Challenges & Learnings

- **Preventing prompt injection and PII leaks before LLM inference:** Solved by isolating customer text inside `<untrusted_customer_message>` delimiters, neutralizing closing tags, detecting instruction-override patterns, and masking sensitive tokens (including Luhn-validated card numbers and API keys) before building prompts.
- **Handling unreliable LLM outputs and external outages:** Solved by combining Gemini `responseSchema` enforcement with a JSON extraction/repair parser, citation ID verification against prompt-injected KB entries, forbidden-claim quarantine, bounded exponential retries, and a thread-safe circuit breaker that degrades to deterministic KB-grounded replies.
- **Windows non-ASCII project paths with Maven:** Packaging a self-contained Spring Boot fat JAR (`mvn -DskipTests package` + `java -jar`) avoids classpath issues when `spring-boot:run` forks processes from directories containing non-ASCII path segments.

## 13. Future Improvements

- Real email channel connectors (IMAP/SMTP, Gmail API, Zendesk/Freshdesk webhooks).
- Vector embedding / semantic search for large knowledge bases beyond keyword scoring.
- Multi-user authentication & role-based access control (RBAC) for reviewers and admins.
- Automated live Gemini integration tests and Docker Compose bundle for Spring Boot + MySQL + React.

## 14. Author

**Satyanarayana J**

- GitHub: [SATYANARAYANA-J](https://github.com/SATYANARAYANA-J)
- Portfolio: [satyanarayana-j.lovable.app]((https://portfolio-satya-ruddy.vercel.app/))
- LinkedIn: [Connect on LinkedIn](https://www.linkedin.com/in/j-satyanarayana)

## 15. License

This project is licensed under the MIT License.
