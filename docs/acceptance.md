# Acceptance record

## Latest verification · 22 December 2026 after the callback fix

**Passed locally.** Docker was offline. Installed PostgreSQL 18.7 ran on loopback in a temporary cluster with separate databases for Maven, browser release checks and recording. The cluster was stopped after verification. No existing database was used.

The current JAR produced `output/SmartCall-Gemini-20261222-081749.webm` (113.88 seconds, 1440 × 1024). Chrome playback advanced without errors and seven sample frames decoded. Sign-in happened before recording.

| FRD check | Result |
| --- | --- |
| A | Passed. Anu was overdue by 90 minutes and Rohan by 30, ahead of hot Kabir. Elapsed time matched the server clock. Repeat ordering and equal-score IDs were stable. |
| B | Passed. Anu remained read-only with history after reload in the recording. Separate checks confirmed declined and opted-out leads both rejected new calls with 409. |
| C | Passed. Live Gemini 3.1 Flash-Lite returned a summary, WARM, an action and 23 Dec 11 AM IST. After correction, save and reload, all four fields and the original wording were verified. |
| D | Passed. Playwright deliberately aborted the suggestion request as a timeout. Tara's notes remained and one manual call persisted after reload. No generated text was simulated. |
| Release checks | Passed. 32 masked leads, wrong PIN and anonymous denial, missing CSRF, invalid date rejection without write, opt-out suppression, duplicate click, empty queue and next schedule, session loss and explicit retry, logout, reload and Java process restart. |

Ran `npm --prefix frontend run lint`, `npm --prefix frontend test` (2 passed) and `.\mvnw.cmd -o -B -ntp verify` in an isolated copy of the current backend (20 passed, 0 failed, 0 skipped). The browser used the packaged JAR with existing production frontend assets. No new frontend build, public deployment, TLS, Docker image build or reviewer access check was performed in this run. The earlier records below describe previous builds.

Local Windows run on 21 December 2026. Java 21, Spring Boot 3.5.16, PostgreSQL 16 Alpine, Node 22.18. The browser uses installed Chrome and Playwright, a US timezone and a random PIN. Each verification run starts its own temporary PostgreSQL container. The browser gets a different database from the Spring suite. Never point the destructive queue exhaustion test at shared data.

## Reproduce from root

Use the JDK directory for JAVA_HOME. For this machine the preinstalled Playwright module is on the following path. Elsewhere set NODE_PATH to the parent of your existing playwright module.

```powershell
$env:JAVA_HOME='C:/Program Files/Java/jdk-21'
$env:NODE_PATH="$HOME/.cache/codex-runtimes/codex-primary-runtime/dependencies/node/node_modules"
npm --prefix frontend run lint
npm --prefix frontend test
npm --prefix frontend run build
.\verify.ps1 -Browser
node checks/secrets.cjs
```

The wrapper runs `.\mvnw.cmd -B -ntp clean verify` in backend. The frontend lint command uses TypeScript diagnostics for unused declarations, missing returns and switch fallthrough. No additional linter was installed. The Node suite uses the built-in test runner. The secret scan checks tracked and non-ignored untracked files plus the shipped JS and CSS against common markers. This is a limited pattern check.

## Automated checks

| Fixture and steps | Expected | Observed |
| --- | --- | --- |
| Fresh migrations and second Spring application context after saving | Same 32 IDs, one copy of each migration, retained call | Pass. IDs 1–32, three migrations and three calls for lead 1 |
| Fixed 10:00 IST clock, callbacks at 09:00, 09:30, 10:00, 10:01 | Earlier promises first, current minute before hot, future hidden until due | Pass. Fixed-clock unit test also advanced one minute |
| Equal scores, mixed contact times, unanswered hot lead | Never contacted first, older contact next, IDs break ties, unanswered scores 20 | Pass. Rank and API assertions |
| Reject wrong PIN, missing CSRF, anonymous queue and AI, expired session, six attempts per client | 401, 403, protected data denied, sixth attempt throttled | Pass. MockMvc checked session ID change and no-store too |
| Stale update, conflicting UUID, identical retry, forced database constraint violation | Reject conflict, one insert on retry, rollback on failed write | Pass. Unchanged version, status and history after rejection |
| Four outcomes and active interest | Blank unanswered allowed, active interest preserved, callback requires future date, blank clears schedule | Pass. Spring and PostgreSQL |
| AI client stubs at 10:00 IST on 21 Dec | Tomorrow 11 AM maps to 22 Dec 11 AM, vague time stays null, no answer has no inferred interest | Pass for supplied fixtures only. No model reasoning tested |
| Invalid JSON, wrong enum, extra fields, overlong fields, past date, timeout, 429 | Reject malformed suggestions and return safe errors | Pass. Parser and stub tests |
| Formatting and offset conversion | 11:00 IST equals 05:30 UTC, INR lakh grouping and None | Pass. Both Node tests |
| A. Open fresh list, compare elapsed time against serverNow, search Neha | Overdue first and recommendation independent of search | Pass. Anu, Rohan then hot Kabir. Neha scheduled, opted-out Arjun suppressed |
| B. Dev not interested and Ira opted out, reload each and POST again | Read-only exclusions with history | Pass. Both new writes returned 409 and each retained one call |
| C. Delay a suggestion and edit notes. Generate a new mock draft for Rohan, change action, apply, save and reload | Ignore stale response, preserve raw notes and corrected action | Pass. Discussed loan options remained with Discuss monthly repayment |
| D. Tara and injected HTTP 504, click manual save twice and reload | Visible notes, retry available and one entry | Pass. Manual after timeout persisted exactly once |
| Anu, enter past callback, switch leads, refresh, inject 503 and retry | Inline error, distinct drafts, retry advances | Pass. Draft survived, Rohan selected after retry |
| Chrome at 390px, submit PIN with Enter | Keyboard login and no horizontal document overflow | Pass. Also inspected desktop screenshot |
| Clear cookies during edit, sign in and explicitly retry Kunal with 11:00 IST | Form retained, no auto-write, 05:30 UTC persisted | Pass. Session loss simulated, 30 minutes of wall time not elapsed |
| Exclude all remaining ready leads in disposable database and log out | No calls due, next scheduled time, null recommendation and 401 | Pass. Session denied after logout |

The initial browser run stopped at an exact-text assertion that included a button. Corrected the selector to target the alert containing the message. The complete rerun passed with `.\verify.ps1 -Quick -Browser` after the full 18-test Maven run passed. Quick mode packages without rerunning Maven tests.

The initial suite ran without live credentials. External hosting, real TLS termination, free-tier behavior and reviewer access are untested.

## Live Gemini follow-up, 21–22 December 2026

The configured gemini-2.5-flash returned HTTP 503 on earlier attempts. An isolated server with a temporary gemini-3.1-flash-lite override received HTTP 200 from Google and returned a validated draft. An outgoing request check verified the model path. The recording used a fresh synthetic database and an authenticated browser. The original private configuration was unchanged.

The live recording is `output/SmartCall-Gemini-20261221-205603.webm` (115.08 seconds, 1440 × 1024). Chrome playback and sample frames were verified. It shows overdue priority, exclusion after reload, a real WARM draft for Rohan, and a deliberately interrupted network request for the failure case. Rohan’s original note, summary, edited action, interest and 22 December 11 AM IST callback were checked after reload. Tara’s manual save produced one history entry. No generated response was substituted.

Additional synthetic requests were intermittent. The first HOT request timed out and a COLD request returned 503. Later checks using a 25-second diagnostic read timeout returned 200 for HOT, COLD, no answer and vague timing. The first three matched the expected interest and absent follow-up. For “Call tomorrow morning” the model supplied a time without evidence. The server now requires a matching clock time in the note. A fresh live controller retest using the normal client returned 200 with both interest and follow-up null. The earlier recording predates this guard and shows an explicit time.

From backend, `.\mvnw.cmd -o -B -ntp '-Dtest=RankTest,ReviewTest' package` passed 6 AI and 3 ranking tests and rebuilt the JAR. Docker was unavailable at that stage, so the full database suite and recorded browser flow were not rerun after this change.

## Packaged release

The Phase 8 clean run repeated lint, 2 Node tests, Vite production build, 18 Maven tests and all browser cases successfully. Playwright then stopped the first Java process, restarted the same JAR against the existing browser database in manual mode, signed back in, compared every seed ID and recovered Rohan's corrected action and raw notes. It saved a new call for Neha with blank Gemini credentials. The JAR used PORT with a dynamically allocated local port.

The private environment generator produced a random PIN in an isolated directory. Compose configuration passed validation with that file. The test copy of the credentials was removed. The Dockerfile was not built because Node and Temurin base images were not cached and additional software was not authorized. The directly packaged JAR was tested instead.

The local recording command in [walkthrough.md](walkthrough.md) produced output/SmartCall-walkthrough.webm (99.8 seconds, captioned, no narration). Chrome opened it and sample frames at 6, 50 and 97 seconds showed the queue, labelled mock review and recovered manual history. The recording and dashboard screenshot stay outside Git. The final secret-pattern scan covered 52 Git candidates and 2 bundled assets without matches.
