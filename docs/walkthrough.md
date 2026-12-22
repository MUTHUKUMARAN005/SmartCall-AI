# Two-minute walkthrough

Use a fresh synthetic database and sign in privately before recording. Keep the terminal and PIN out of frame. The recorded demo uses the explicitly labelled mock and an intercepted timeout.

| Time | Show and explain |
| --- | --- |
| 00–25 s | A. Compare Anu and Rohan with hot Kabir. The longest-overdue promise comes first. Show Neha in Scheduled. Explain that identical scores use due time, oldest contact, then ID. |
| 25–50 s | B. Mark Anu not interested, type a note and save. Show Rohan moving up. Reload, open Excluded and show Anu's history and missing save controls. The API also rejects another call. |
| 50–90 s | C. Enter Rohan's original note, generate a labelled mock draft and correct the next action to Discuss monthly repayment. Apply, save, reload and show the unchanged note with the edited action. State that the mock demonstrates review and persistence only. |
| 90–120 s | D. Select Tara. Simulate a suggestion timeout in Playwright. Show that the note remains, choose Save manually, reload and show a single history entry. |

Run `.\verify.ps1 -Browser -Quick -Walkthrough` from root after the production frontend build with the environment in [acceptance.md](acceptance.md). Requires installed Playwright, its matching FFmpeg and Chrome. The command records a captioned WebM under output. It uses a disposable database and authenticates outside the recorded context.

## Interview checklist

- Explain the one-clock ranking order and why local search cannot affect recommendations.
- Show both the read-only view and the transactional exclusion check.
- Convert 11:00 IST to 05:30 UTC. Explain why a datetime-local input needs an explicit India offset.
- Contrast a retry of the same request with an edit from another tab. Demonstrate the version and UUID checks.
- Trace the save path. The call service never invokes Gemini. Review only proposes fields. The caller explicitly applies and saves.
- Describe which checks used mocks and what still needs a live model, TLS host and personal review.
