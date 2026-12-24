# AI Novel Studio — Rebuild Plan

## Product objective

Transform the current Android app from a basic novel notebook into an AI-assisted novel production studio. The AI must be able to create story material from a premise, not merely provide a place where the user types everything manually. The user acts as director/editor and approves important creative decisions.

## Confirmed product constraints

- Android application for one personal Android device.
- Local-first storage; manuscripts and project data remain on-device by default.
- Online AI is optional and requires an internet connection.
- Multi-provider / multi-model design. Provider credentials are configured by the user in the app and must never be committed to source control.
- Preserve existing projects stored in SharedPreferences during migration.
- Indonesian-first interface.
- No automatic canon overwrite: changes to established canon require user approval.

## Current repository audit (2026-12-24)

The repository contains only the Android Gradle project, one Compose activity, the manifest, README, and a GitHub Actions APK workflow. The application model is a single Novel record containing id, title, synopsis, manuscript, and updatedAt. Persistence serializes the entire novel list into one SharedPreferences JSON value. The UI is a library screen and a plain manuscript editor.

Confirmed missing capabilities:
- AI provider configuration, API requests, model selection, prompt orchestration, generation state, retry/error handling.
- Premise-to-outline and premise-to-chapter generation.
- Story architect, worldbuilding, character studio, plot/arc/chapter planning.
- Chapter-level manuscript management, continuity checking, canon and long-term project memory.
- AI drafting, rewrite/paraphrase, prose quality review.
- Database-backed persistence, import/export, backups, and version history.
- Automated tests and UI navigation beyond the single-screen/editor flow.

The existing source is not a partially working AI writer: it is a basic local writing notebook. A successful APK build only confirms compilation, not AI functionality.

## Target information architecture

1. Home / Dashboard — resume projects, start a novel with AI, recent activity.
2. Novel Library — projects, search, sorting, archive, backup/export.
3. Story Architect — premise expansion, genre, tone, audience, central conflict, story promise.
4. Worldbuilding — setting, rules, factions, locations, cultivation/power systems where relevant.
5. Character Studio — profiles, goals, motivations, relationships, development arcs.
6. Plot Planner — major arcs, subplots, chapter outlines, scene beats.
7. AI Chapter Writer — generate a chapter from approved outline and canon; continue, expand, or regenerate selected sections.
8. Manuscript Editor — chapter navigation, autosave, version history, export.
9. AI Editor — paraphrase, style refinement, dialogue, pacing, exposition and repetitive-phrase review.
10. Continuity & Canon — timeline, character state, facts, unresolved threads, approved canon.
11. AI Model Settings — providers, model per task, connection test, privacy/cost controls.

## Required generation workflow

Premise → story blueprint → world and character dossiers → major arcs → chapter outline → user approval → chapter draft → continuity/style checks → user revision/approval → saved manuscript.

Each generation stage must show progress, preserve the source input, support retry, and save its output locally. Generation must not silently replace approved canon or existing manuscript text.

## Technical direction

- Keep the current Android application ID to support upgrades.
- Introduce a layered architecture: Compose UI, ViewModels/use cases, repositories, local data layer, and AI provider layer.
- Migrate existing SharedPreferences JSON records into structured local persistence before removing the old storage path. Keep a rollback/backup route and verify migration counts.
- Store large manuscripts by project/chapter rather than one giant JSON preference value.
- Use Android Keystore-backed encryption for locally stored provider credentials where practical; never put secrets in GitHub files or APK source constants.
- Add network permission and resilient HTTP handling only when the AI integration phase begins.
- Keep AI calls behind provider interfaces so providers/models can be added without rewriting the UI.
- Make offline/local editing fully usable when no provider is configured.

## Delivery phases and acceptance criteria

### Phase 0 — Audit and safety baseline
- Inventory every tracked file and build workflow.
- Confirm the latest APK workflow result.
- Document data model, migration risks, and acceptance checklist.
- Work on a dedicated rebuild branch; do not destroy main or existing user data.

### Phase 1 — Application foundation and navigation
- Replace the notebook-only landing screen with the studio dashboard and clear navigation.
- Introduce project-centric data structures and chapter navigation.
- Preserve legacy projects and verify migration.
- Add empty states, loading/error states, and basic UI tests.

### Phase 2 — Local writing workspace
- Implement project metadata, chapters, autosave, word/character counts, version snapshots, import/export, and backup/restore.
- Verify long manuscripts and app restart recovery.

### Phase 3 — AI provider foundation
- Provider/model settings UI, secure credential storage, connectivity test, model routing, timeout/retry, usage/error feedback.
- No provider key is required for offline editing.
- Never log API keys or include them in repository commits.

### Phase 4 — Actual AI story production
- Implement premise-to-blueprint, worldbuilding, character dossiers, arc/chapter outline, and chapter drafting.
- The AI must produce a usable story draft from user-approved premise/outline.
- Save generated content as drafts; never silently overwrite user-approved content.

### Phase 5 — Editorial intelligence
- Paraphrase and rewrite selected passages.
- Continuity checks, canon approval, timeline and character-state tracking.
- Repetition, generic phrasing, dialogue, pacing, exposition and style-mismatch diagnostics.

### Phase 6 — Verification and release
- Run clean Gradle build and automated tests.
- Test fresh install, upgrade/migration, offline mode, missing/invalid API key, provider failure, generation retry, large text, autosave/restart, export/import, and deletion.
- Publish APK only after all build checks pass and provide a concise change log.

## Release gate checklist

- [ ] Existing SharedPreferences novels are migrated and counted; no silent data loss.
- [ ] Home screen has working navigation to the promised studio areas.
- [ ] Local writing works without internet or AI configuration.
- [ ] AI can create a blueprint and a chapter draft from a premise.
- [ ] Generated output is saved locally and remains after app restart.
- [ ] API credentials are not present in source, logs, or commits.
- [ ] Canon and existing manuscript are not overwritten without approval.
- [ ] Export/import and backup/restore are verified.
- [ ] Build and automated tests pass.
- [ ] APK artifact is available and its commit/build identity is reported.

## Current status (2026-12-24)

Implemented on `rebuild/ai-writer-foundation`:
- Dashboard and local novel library.
- SQLite schema v2 with legacy SharedPreferences backup/migration, project records, multiple chapters, version snapshots, and project documents.
- Chapter workspace with autosave, manual save, chapter creation, and version restore.
- Local project materials for blueprint, worldbuilding, character notes, and explicitly approved canon.
- JSON project backup export/import.
- Encrypted API-key storage using Android Keystore.
- Multiple saved OpenAI-compatible provider/model profiles and connection test.
- OpenAI-compatible chat client over HTTPS.
- AI blueprint generation, chapter-outline generation, chapter drafting, non-destructive AI rewrite, and continuity review.

Verification:
- The earlier storage, chapter workspace, AI client, and initial settings commits passed GitHub Actions builds.
- Later combined commits exposed compile errors during integration; fixes are committed and the latest runs must be checked before distributing an APK.
- A successful compile is not a substitute for on-device verification of migration, backup restore, API compatibility, and long-session autosave.

Still required before release:
- Verify the newest full build and uploaded artifact.
- Add robust multi-profile task routing (select different models for architect, writer, and editor tasks).
- Improve project library search/sort/archive and deletion confirmation.
- Add richer scene/arc/subplot planning and structured character/worldbuilding records rather than only project notes.
- Validate import/export, backup recovery, migration, and long manuscripts on an actual Android device.
- Add provider-specific compatibility where required and test invalid key, timeout, rate-limit, and network-loss behavior.
- Verify API-key encryption, task routing, AI draft generation, non-destructive editing, and continuity review with a real provider account (without committing credentials).
- Run the release checklist below on a clean install and an upgrade install.

Do not label the app feature-complete until all release-gate items are tested and pass.
