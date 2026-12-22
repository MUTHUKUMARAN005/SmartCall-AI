# Build log

**22 December final local check.** Codex ran the current backend against temporary PostgreSQL 18.7 with Docker offline. All 20 Maven tests, lint, both Node tests and Chrome release checks passed. The post-fix A–D video used live Gemini 3.1 Flash-Lite and a deliberate timeout only for D. Verified Chrome playback of the 113.88-second recording. See [acceptance.md](acceptance.md).

**21–22 December follow-up.** Codex tested live Gemini 3.1 Flash-Lite using a temporary model override, verified the corrected response after reload and recorded a private 115.08-second walkthrough. A live vague-time mismatch prompted a server-side clock-time check. The live controller retest and nine targeted offline Maven tests passed. See [acceptance.md](acceptance.md) for the exact command, intermittent provider failures and rerun limits.

Codex read the assessment and development prompts, implemented the project and ran local checks. The starting folder was empty without Git metadata. Initialized Git locally. No personal review or external submission is assumed.

1. Bootstrap. The wrapper downloaded Maven because global Maven was absent. Used PostgreSQL transaction time in V2 and a UTC Clock for requests. Ran `npm install --no-audit` inside frontend, `npm --prefix frontend run build` and `.\verify.ps1` from root. Production build passed. All 5 initial Spring tests passed, including a fresh database and a second Spring context with 32 identical IDs, the saved exclusion and unchanged raw notes. The later phases reconcile the initial implementation with the numbered contracts.

2. Session. Switched both clients to /api/csrf, /api/login, /api/logout and /api/session. `.\verify.ps1` passed 11 tests including simulated expired session, client throttling and fixation protection. `npm --prefix frontend run build` passed. `Select-String -Path frontend/dist/assets/*.js -Quiet -Pattern 'APP_PIN|GEMINI_API_KEY|DB_PASSWORD|AIza[\w-]{35}'` found no markers.

3. Queue. `.\verify.ps1` passed 13 tests including fixed 10:00 IST ordering, minute rollover, no eligible leads, anonymous denial and detail 404. `frontend/node_modules/.bin/tsc.cmd -p frontend --noEmit` passed. Server emits recommendedId and nullable scores.

4. Atomic calls. `.\verify.ps1` passed 16 tests. Verified all outcomes, opt-out, rejected dates, stale version, retry and conflict, schedule clearing, rollback on an induced constraint violation and restart history. V3 adds a request fingerprint and expands action length without reseeding.

5. Dashboard. `npm --prefix frontend run build` passed. With the preinstalled Playwright module on NODE_PATH, `.\verify.ps1 -Browser -Quick` packaged the jar and Chrome passed Enter sign-in, switching, draft recovery on refresh, 390px width, HTTP 503 save retry and next selection. Inspected the 1440px screenshot. The Windows Java launcher left its child running after the test, so stopped that process and changed the harness to prefer JAVA_HOME.

6. AI review. `npm --prefix frontend run build` and `.\verify.ps1 -Browser` passed. 18 backend tests, including 4 AI tests with stubbed responses. Chrome ignored a delayed response after a notes change and persisted an edited mock action with the original notes after reload. No key or model available, so no live request. Removed the UI failure switch.

7. Acceptance. TypeScript lint passed, two Node tests passed, Vite built and Maven clean verify passed 18 tests. Fixed the invalid-date alert selector and reran Chrome with `./verify.ps1 -Quick -Browser`. All A–D and release assertions passed locally with mock C and intercepted D. See docs/acceptance.md for commands, fixtures and scope.

8. Package. Ran `npm --prefix frontend ci --offline --no-audit --no-fund` using the cached locked dependencies. Repeated the commands in acceptance.md, including `.\verify.ps1 -Browser`. Lint, 2 Node tests, production build, 18 Maven tests, A–D and the JAR restart/manual save passed. `docker compose --profile app config --quiet` passed with temporary variables. Also tested local-env.ps1 in tmp/env-check with `docker compose --env-file tmp/env-check/.env --profile app config --quiet` and removed the temporary credentials. `node checks/secrets.cjs` found no matches. `.\verify.ps1 -Browser -Quick -Walkthrough` produced a captioned WebM. Chrome playback reported 99.8s at 1440×1024. Inspected frames at 6s, 50s and 97s. No live model, Docker image build, deployment or sharing. The base images were absent and no additional software was installed for this phase.
