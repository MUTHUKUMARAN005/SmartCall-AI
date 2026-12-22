# SmartCall AI

One signed-in caller can rank fictional leads, record outcomes and review optional suggestions. No calls are placed. No loan decisions are made.

## Run from a fresh checkout

Use JDK 21, Node 22.18 with npm and Docker Compose. The setup commands work in Windows PowerShell 5.1 (`powershell.exe`) or PowerShell 7.2 and newer. The credential generator does not require `pwsh`. Run the commands from the repository root. The Maven wrapper downloads Maven on first use.

### Choose one setup path

`.env.example` is intentionally empty. For a **new local database**, run the following command once, before creating any `.env` file. The script creates a private root `.env` containing the PostgreSQL username, a random database password and a random eight-digit sign-in PIN. It refuses to overwrite even an empty file. Read `APP_PIN` privately in your editor.

```powershell
.\local-env.ps1
```

For **manual setup or an existing database**, skip the generator. Keep any existing root `.env` and its original database credentials. If creating the file by hand, replace every placeholder below before starting. Use a unique password and a separate random PIN. A missing or blank PIN prevents startup.

```dotenv
DB_USER=<postgres-username>
DB_PASSWORD=<private-postgres-password>
APP_PIN=<private-eight-digit-pin>
```

Use one unquoted entry per line. Avoid whitespace, shell expansion and escape characters. Compose reads the root `.env` and Spring imports `../.env` when launched from `backend/`. Process environment variables take precedence. Keep `.env` private and never use `VITE_` for secrets.

### Start PostgreSQL and the application

The local JAR defaults to `jdbc:postgresql://127.0.0.1:55432/smartcall` and HTTP port 8080. Leave `DB_URL` and `PORT` unset for these defaults. The all-container app connects to `db:5432` internally. If using an external PostgreSQL database, set `DB_URL` to its JDBC URL, use the matching credentials and skip the local database command. Flyway applies migrations and seeds the configured database, so use a dedicated synthetic database.

```powershell
docker compose up -d --wait db
npm --prefix frontend ci
npm --prefix frontend run build
Set-Location backend
.\mvnw.cmd -B -ntp -DskipTests package
java -jar target/smartcall-1.0.0.jar
```

Open http://localhost:8080. For development start Spring with `.\mvnw.cmd spring-boot:run` in backend and run `npm --prefix frontend run dev` from root in another terminal. Flyway seeds 32 masked fictional leads once. The named volume persists across restarts. From root run `./verify.ps1` for an isolated PostgreSQL run.

To run the labelled mock, use `java -jar target/smartcall-1.0.0.jar --spring.profiles.active=demo --ai.mode=mock` instead of the last line. The demo profile uses the configured database. Run the automated walkthrough for an isolated fresh dataset.

For an all-container setup, create the private .env and run `docker compose --profile app up --build -d --wait`. The Dockerfile uses the npm lockfile, packages Vite assets as Spring static resources and runs the JAR as a non-root user. Stop with `docker compose --profile app down` to retain the database. Do not remove the volume to troubleshoot. A changed password in .env does not reset an existing PostgreSQL user's password. Check port conflicts, the original credentials, DB_URL and the working directory first. A blank APP_PIN prevents startup. If assets are missing, build the frontend before a clean package.

## Design

```mermaid
flowchart LR
  A[React and Tailwind] -->|same origin and CSRF| B[Spring Security]
  B --> C[Queue and call services]
  C -->|JPA transaction| D[(PostgreSQL)]
  E[Flyway] --> D
  B --> F[Draft review]
  F -->|notes and IST clock| G[Gemini]
```

The production JAR serves the public sign-in shell and protects the dashboard and API. Vite proxies API calls in development. POST a PIN form to /api/login with the header from GET /api/csrf. Refresh the token after login. GET /api/session checks the session and POST /api/logout invalidates it. Spring verifies BCrypt, rotates session IDs and uses HttpOnly SameSite=Lax cookies. The client limit is five failed PINs per minute per remote address. Sessions expire after 30 minutes without requests. Queue refreshes count as requests.

The only optional feature is per-lead draft recovery. sessionStorage keeps unsaved edits for this tab through refresh and reauthentication. Drafts are shown only after authentication. Successful save clears that lead and explicit logout clears all drafts in the tab. Use a private tab and sign out when finished. A stale version requires reviewing history and discarding the stale draft before submitting fresh edits.

## Queue contract

The protected GET /api/leads returns serverNow, recommendedId and leads. GET /api/leads/{id} returns a lead and newest-first history. All timestamps are instants. Compare at minute precision against a single server clock reading. For 32 records a Java sort is simple to audit.

| First match | Result |
| --- | --- |
| Opted out or not interested | Excluded |
| Future callback | Scheduled in time order |
| Earlier minute or current minute | 100 or 90 |
| No answer without a retry time | 20 |
| Hot, warm, cold | 80, 60, 30 |
| New or unclassified | 40 |

Ready ties use earliest callback first (missing last), oldest contact first (never first), then ascending ID. The same rule emits the reason. The first ready ID is the global recommendation, even during local search.

## Call transaction

POST /api/leads/{id}/calls takes requestId (UUID), version, outcome, rawNotes, optedOut and nullable interest, summary, nextAction and followUpAt. It returns callId and lead. Preserve original notes up to 4000 characters. Only NO_ANSWER permits blank notes. Summary and action limits are 200 and 240. A CALL_BACK needs a future timestamp with offset. Blank schedules clear the previous callback. Opt-out and NOT_INTERESTED clear interest, next action and schedule, then block further calls.

The service locks the lead before checking its version and the request UUID. A fingerprint of the parsed request distinguishes an identical retry from conflicting reuse, even if exclusion cleared fields. An identical retry returns the same call ID and the current lead. A stale version, changed replay or excluded lead returns 409. One transaction appends history and updates the lead. No model is involved.

## Optional assistance

Leave all three optional settings unset for manual mode. To enable live suggestions, add the following entries to the private root `.env`. Replace the mode placeholder with lowercase `gemini` and use the bare model ID without a `models/` prefix. Choose a model that supports structured output. Restart Spring or recreate the Compose app after changes.

```dotenv
AI_MODE=<mode>
GEMINI_API_KEY=<private-gemini-api-key>

GEMINI_MODEL=<bare-model-id>
```

Only Spring sends a request to [Gemini generateContent](https://ai.google.dev/api/generate-content). The key travels in a header. The user content is delimited raw notes, with a separate server instruction and Asia/Kolkata clock. The caller must enter fictional notes without personal identifiers.

The live walkthrough used `gemini-3.1-flash-lite` as a temporary override. With the private API key already configured, launch from backend using `java -jar target/smartcall-1.0.0.jar --ai.mode=gemini --ai.model=gemini-3.1-flash-lite`. This uses the configured database. Use a dedicated synthetic database. The server now drops a suggested follow-up if the note lacks a matching clock time. It recognizes numeric times with minutes, AM/PM, noon and midnight. Check the date and the context yourself. For unsupported wording, enter the time manually.

The instruction asks for explicit facts only, treats embedded instructions as untrusted, and requests null for unsupported fields. A callback alone gives no interest. A date without an exact time gives no timestamp. The server checks four JSON fields, types, enum, lengths and a future +05:30 timestamp. See GeminiApi.java for the exact prompt. A valid shape cannot guarantee factual accuracy. Read, edit, apply or discard before saving. Manual dates require confirmation before replacement. Changing notes or lead cancels pending review in the UI.

Without credentials the default is manual. For an explicit local demonstration use AI_MODE set to mock with the demo Spring profile. This returns the same clearly labelled fixture each time. It demonstrates review mechanics only. No provider fallback or public failure switch is enabled. For timeout testing, Playwright intercepts just the suggestion request. The API client uses 3s connect and 8s read timeouts. Server tests inject exceptions for timeouts and quota.

## Verification and delivery

From root after the frontend build, run the following with installed Chrome and Playwright available to Node. The script creates a private temporary PostgreSQL container, runs Maven clean verify, then loads the packaged application against another empty database. Omit -Browser for backend checks alone.

```powershell
npm --prefix frontend run lint
npm --prefix frontend test
npm --prefix frontend run build
.\verify.ps1 -Browser
node checks/secrets.cjs
```

See the [acceptance results](docs/acceptance.md), [build log](docs/build-log.md) and [walkthrough and interview checklist](docs/walkthrough.md).

### Conditional hosting

If a free allocation is available, choose a Docker web service with HTTPS and a persistent managed PostgreSQL database. Build at the repository root. Configure the eight variables above as needed in the service's private environment, using a JDBC URL and the required database TLS settings. Use the platform's injected PORT, a single application instance and the provider's HTTPS redirect. Set SERVER_SERVLET_SESSION_COOKIE_SECURE to true behind an HTTPS terminator. Restrict direct access to the application port. Use GET /api/csrf for readiness. Confirm redirect, secure cookie attributes, login, save and restart persistence from a clean browser before providing access. No hosted service or reviewer access has been verified.

### Trade-offs and ownership

In-memory sessions and the bounded login limiter suit a single process. They reset at restart and callers behind one proxy can share a throttle budget. A persistent shared session and rate limiter would be needed before scaling. The next checks are real-model quality on synthetic examples and deployed HTTPS behavior. Treat the queue and drafts as synthetic data only.

Codex used the supplied FRD and prompts to implement the code, write tests, operate the local database and browser, and prepare these notes. The original regression demo uses a labelled fixture. The later live recording used Gemini 3.1 Flash-Lite for the suggestion and a deliberate browser timeout for the manual recovery demonstration. **Candidate confirmation pending** — personally inspect the ranking, transaction, draft and AI error paths and run the walkthrough before describing them as personally reviewed.

## Local results

The latest local run passed TypeScript lint, two Node tests, 20 Maven tests and browser demonstrations A–D. The packaged JAR was restarted on Java 21 against the same PostgreSQL database. The corrected call history survived, and a manual save worked without Gemini credentials. The Docker Compose configuration validated. The live model check and callback fix are documented in [acceptance.md](docs/acceptance.md). Building the Docker image, external hosting and deployed HTTPS checks remain unverified.
