# ShiftSync

ShiftSync is a restaurant shift swapping and scheduling Android app built to demonstrate the kind of product and engineering judgment expected in a modern scheduling product. It uses Jetpack Compose, Clean Architecture, MVVM, Kotlin Flow, durable Room storage, Retrofit-ready API boundaries, and focused scheduling business rules.

## What It Does

- Weekly roster with assigned shifts, roles, sections, times, and status badges.
- Trade marketplace where coworkers can claim unassigned or teammate-posted shifts. Posting retains the original owner until a successful claim transfers the assignment.
- Clearly labeled **Demo employee** selector to exercise the two-person workflow on one device; this is local sample identity selection, not authentication. The selection resets to Maya after process restart.
- On-device persistence for claims, open-board posts, targeted requests, and their notes across app restarts; the sample schedule is seeded once.
- Swap request flow that lets staff post to the open board or target a teammate.
- Atomic ownership transfer with saved-state checks for self-claims, unavailable shifts, unknown employees, overlap, minimum rest, and weekly hour limits. Competing claims cannot overwrite a winner or jointly exceed the weekly limit.
- Successful claims accept pending open-board requests and reject superseded targeted requests in the same transaction. The Requests tab shows sent/received request history, notes, shift details, timestamps, and persisted Pending/Accepted/Rejected/Cancelled statuses. All, To respond, Sent, and Resolved filters show live counts and specific empty states while retaining participant scoping and newest-first order. To respond means a pending targeted offer addressed to the selected employee, not a guarantee of schedule eligibility. Changing demo employee resets the view to All; controls scroll horizontally on narrow screens. Named recipients can accept or decline pending targeted requests from Requests. Both actions first show a confirmation with the shift, sender, note, and intended outcome; Go back/dismiss performs no write. A prompt is cleared if the visible request changes or the demo employee switches. Confirmation rechecks visible state, while atomic repository validation remains authoritative. Acceptance atomically validates the saved owner/status and schedule eligibility before transferring ownership; decline keeps sender ownership. A new offer supersedes older pending offers for that shift. Repeated/stale/unrelated responses fail without changing state. Senders can withdraw pending targeted or open-board offers from Requests after confirmation. Withdrawal keeps their assignment, restores Confirmed status, removes open-board availability, and records Cancelled without deleting the note/history. Cancellation and acceptance/claim compete atomically; a completed transfer cannot be undone by withdrawal.
- Smart Shift Assistant that drafts polite swap notes and summarizes weekly hours, coverage gaps, and wage estimates.

## Architecture

```mermaid
flowchart LR
    UI["Jetpack Compose UI"] --> VM["MainViewModel"]
    VM --> UC["Use Cases"]
    UC --> REPO["ScheduleRepository"]
    REPO --> ROOM["Room database (active)"]
    REPO -. "future integration" .-> API["Retrofit REST APIs (not connected)"]
    REPO -. "future integration" .-> AI["AI Assistant API (not connected)"]
```

The project is organized by layer:

- `presentation`: Compose screens, dialog state, and `MainViewModel`.
- `domain`: business models, repository contract, and use cases.
- `data`: Room entities/DAO, Retrofit DTOs, offline-first repository, and seeded sample repository.

## Key Technical Decisions

- **Clean Architecture + MVVM:** scheduling rules live in use cases, keeping UI state simple and testable.
- **Repository pattern:** the UI depends on `ScheduleRepository`, so local cache, REST sync, and AI service details remain replaceable.
- **Kotlin Flow:** roster and marketplace screens update reactively as shifts are traded or claimed.
- **Durable local storage:** the app uses `OfflineFirstScheduleRepository` and a single application-scoped Room database. Initial seeding and shift/request writes are transactional. Existing data is never overwritten during startup; an empty open board stays empty. `InMemoryScheduleRepository` remains a lightweight test fixture. This is local persistence, not server sync.
- **Conflict rules in domain layer:** eligibility rules are checked by the repository inside the Room write transaction (or the fixture mutex). The UI snapshot is never the source of truth for a claim. Posting also checks the expected owner to reject stale dialogs after a transfer.

Architecture decisions are documented in [docs/adr](docs/adr), starting with the offline-first scheduling boundary.

## AI Workflow Transparency

The Smart Shift Assistant boundary is intentionally explicit. In production, `AssistantApi` can point at OpenAI, Gemini, or an internal scheduling service. In this sample, the repository returns deterministic AI-style text so the app remains demoable without secrets.

Codex assisted with triage, persistence wiring, transaction/error handling, tests, and documentation. Build/test claims below are grounded in actual CI results; device verification is reported separately.

## Testing

Included tests:

- `ValidateTradeEligibilityUseCaseTest`: overlapping shifts, max-hour violations, and valid claims.
- `RequestShiftSwapUseCaseTest`: smart-note path and open-board posting.
- `CalculateWeeklyScheduleMetricsUseCaseTest`: weekly hours, dinner shift count, and estimated earnings.
- `SwapRequestDialogTest`: device instrumentation with controlled reason/recipient state and assertions on the submitted input.
- `RequestOwnershipDeviceFlowTest`: full Compose app UI with an isolated real Room database; sender posts a targeted request, recipient reviews history and confirms Accept/Decline, then both histories and roster ownership are checked. These tests require API 29+ for MediaStore screenshot retention; CI uses API 35. They do not launch the production MainActivity or verify process restart.
- `PersistentScheduleRepositoryTest`: real file-backed Room database under Robolectric; reopen durability, seeding, transaction rollback, posted-shift transfers and request resolution, stale ownership, rejected claims, competing claims, concurrent weekly limits, rest checks, reactive queries, and stored wage rates.
- `RequestResponseConfirmationTest`: no-write prompt/dismissal, confirmed accept/decline, duplicate confirmation, stale withdrawal, and demo employee changes.
- `FilterRequestHistoryUseCaseTest`: participant isolation, incoming/sent/resolved views, counts, empty history, and accepted/declined/cancelled transitions; Room tests also check filtered history after reopening the database.
- `RequestCancellationFlowTest`: sender-only withdrawal, both histories, coverage refresh, duplicate-tap protection, and profile locking.
- `TargetedRequestFlowTest`: recipient acceptance, both histories/rosters/hours, decline, and in-flight response protection.
- `BuildRequestHistoryUseCaseTest`: participant filtering, newest-first ordering, status/note retention, and missing-record fallbacks.
- `ClaimOwnershipFlowTest`: two employees posting/claiming through ViewModels, roster and insight refreshes, local employee switching, and duplicate-tap protection.
- `ScheduleStorageStateTest`: startup retry and save-error behavior through ViewModel state.

Run from the project root with JDK 17, Gradle 8.9, and Android SDK 35 installed (there is currently no Gradle wrapper):

```bash
bash scripts/validate-project.sh
gradle assembleDebug testDebugUnitTest assembleDebugAndroidTest
gradle testReleaseUnitTest
# Requires a connected Android device or emulator:
gradle connectedDebugAndroidTest
```

Use separate Gradle invocations for the two variants: their current Room schema export path is shared, so cold parallel variant builds can race.

CI builds the debug APK, runs all JVM tests in debug and release, and compiles instrumentation tests. A separate API 35 x86_64 emulator job executes device instrumentation, reports exact JUnit counts, and retains XML/HTML, logs, device configuration, and UI walkthrough screenshots. Missing results, failures, or skips fail the verification step. Project validation alone checks structure and documentation; it does not execute Kotlin tests. `CoverageInsightFlowTest` checks seeded repository → use cases → ViewModel state after claiming and posting open shifts. Local instrumentation execution requires a connected device/emulator. Hosted emulator execution and its current results must be checked in Actions; compilation alone is not a device pass.

## Live status

Not live yet — blocked by release preparation and distribution. There is no verified public app listing or live URL. This is a Kotlin/Android demo, not a hosted website. It seeds restaurant sample data into a local Room database once. Claims and requests persist across restarts; sample dates are not rolled forward automatically. Uninstalling or clearing app storage resets local data. Retrofit boundaries are not connected; there is no authentication, multi-device sync, or production backend. The assistant uses deterministic local text rather than a live AI service. No API key is required for the current app.

## Demo Entry Point

`ShiftSyncApplication` owns `shiftsync.db` and the persistent repository. `MainActivity` wires it into the ViewModel; startup seeds the database on a background Room transaction before observing it. Loading failures offer Retry, and failed writes retain the swap input and show an error.

To exercise ownership: as Maya, post a roster shift to the open board. It remains in Maya’s roster; Marketplace identifies the owner and disables self-claim. Use **Demo employee** to select Sam, claim the posted shift, then switch back to Maya. The shift should be removed from Maya’s roster and added to Sam’s, with updated hours and coverage gaps. Open Requests as each participant to inspect the saved status and note. For a targeted offer, send to Sam, switch to Sam, and choose Accept or Decline in Requests; confirm both histories and rosters update. Force-stop and relaunch to check durability (the demo employee selection resets to Maya). Conflicting or stale claims show an error and keep the current owner. Employee switching and repeated claim taps are disabled during a write. Rotation uses the same application database and ViewModel. The CI emulator exercises request/dialog taps in an isolated Room-backed Compose test host. Physical devices, production MainActivity bootstrap, and lifecycle/process-death behavior remain unverified; Robolectric database tests are JVM tests, not device tests.

For a reviewer-facing walkthrough, use [docs/demo-checklist.md](docs/demo-checklist.md).

## Production security boundary

The APK is a local synthetic-data demo, not an employee account system. Its
manifest deliberately excludes Internet permission, disables app backup and
cleartext traffic; the UI warns against entering real personnel information.
Choosing a demo employee never establishes an authenticated identity.

Do not simply connect the existing Retrofit interface to a production database.
Before any real organization pilot, implement:

1. Server authentication with short-lived sessions, revocation and rate limits.
   Derive actor identity from the authenticated server principal, never from a
   submitted employeeId or selected UI role.
2. Tenant-scoped membership and role policy; every shift, employee and request
   lookup must include organization scope and reject unrelated record identifiers.
   Restrict manager-only operations server-side.
3. Transactional server-side eligibility/ownership checks for claim, accept,
   decline and withdrawal; compare expected state/version, enforce conflicts
   with a database transaction, and reject repeat operations safely.
4. HTTPS-only transport, minimal data collection and logs, protected local
   storage, and secure key handling. Enable only required network permissions
   in the production application.
5. Integration tests proving cross-tenant reads/writes are denied; forged
   employee/manager claims do not change permissions; stale/competing trades
   cannot overwrite the winner; expired/revoked sessions fail; and real
   employee data never appears in unauthenticated responses.

The local repository tests are useful domain tests, not proof of server access
control; no production backend exists today.

The Android CI builds debug APKs, runs JVM tests, and installs the candidate
on an API 35 emulator for synthetic instrumentation; these jobs do not publish
to Google Play or distribute an APK. The installed-package security test checks
the actual target package's permission list, backup/cleartext settings and
MainActivity warning. A successful emulator run is not physical-device or
production-authentication verification.
