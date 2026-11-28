# Video editor implementation plan

> **For agentic workers:** Use superpowers:executing-plans. Implement in the current feature worktree and get one independent review at the end.

**Goal:** Import video recipes directly into the Mirabelle recipe editor.

**Architecture:** The video controller selects a single result through a ViewModel callback. The existing editor owns all recipe fields and save validation. The import section shows status, multiple-result choices, and source details.

**Tech stack:** Existing Kotlin, Compose Multiplatform, coroutines, and resource translations.

**Spec:** ../specs/2026-10-24-video-editor-design.md

## Constraints

Use existing form components and design tokens. Keep changes local until visual approval. Do not change the server contract, main, or primary checkouts.

## Review focus

- A late result after editing or leaving must not replace user work.
- A missing quantity must require correction or explicit acceptance before save.
- Multiple recipes must require an inline choice without an automatic database write.
- A repeated request must reuse a completed result without another paid call.
- Progress, errors, and source details must work at narrow widths and in French.

## Tasks

- [x] Add failing ViewModel tests for direct unsaved application and quantity review; include late-response tests.
- [x] Add controller selection/cancellation, connect it to the ViewModel, and pass controller and ViewModel tests.
- [x] Replace the dialog with the existing form sections, inline status and source disclosure. Translate new labels and style quantity review with existing tokens.
- [x] Run the full project gate, relevant cross-platform UI tests, and Docker build. Get independent review and prepare actual desktop and compact screenshots.
- [ ] Get fresh visual approval before any main merge or push.

## Execution record

User direction is clear: follow the existing Mirabelle UI and use the recipe editor directly. Proceed with local implementation; approval applies to the implemented visual result before merge.

- Initial tests: direct editor application and unknown-quantity review failed before implementation, then passed.
- Independent review found a late-error race and quantity rounding. Regression tests reproduced both failures. The fixes use request generations and exact numeric strings.
- Treat stale source status as important for this flow: showing the video heading after a website import names the wrong source. Clear the video status when another import starts; its regression failed before the fix.
- Visual checks must cover compact French text and long choices. Live provider billing and extraction quality use the existing services and remain outside this UI revision.
- All 46 Android host UI tests and 41 Wasm UI tests pass. The full gate also passes, including shared/server/brand tests, Android debug packaging, and iOS simulator framework linking. See the external review archive for logs.
- Actual phone layout exposed a clipped long recipe choice. The existing action chip now permits multiple lines for recipe choices and retry text, while other consumers keep their existing single-line layout.
- Final production image passed packaging. The final browser checks passed for direct editor filling, blocked unknown-quantity saving, explicit valid saving, long multi-recipe selection, source disclosure, and the French error fallback. No browser page errors were recorded.
