# Repository Agent Skills

Skills are checked into .agents/skills for project use. Selection is task-specific; root AGENTS.md and FinTracking financial rules take precedence over upstream examples. The approved sources were cloned at fixed revisions and copied manually. The upstream installation scripts were inspected and not executed.

| Source | Installed revision | License | Installed skills |
| --- | --- | --- | --- |
| [GuillemRoca/agent-skills-android](https://github.com/GuillemRoca/agent-skills-android) | 68fd141eec5ad2029ae8393e510dbe46dea48c36 | MIT, .agents/LICENSE.agent-skills-android | android-accessibility, android-architecture, android-data-persistence, android-device-testing, android-ui-engineering, api-and-interface-design, code-review-and-quality, deprecation-and-migration, documentation-and-adrs, incremental-implementation, security-and-hardening, test-driven-development |
| [santimattius/performance-compose-skills](https://github.com/santimattius/performance-compose-skills) | 58d13816688bb67a4e1e7e03277e27feeffd3171 | Apache-2.0, .agents/LICENSE.performance-compose-skills | compose-architecture, compose-audit, compose-composition-core, compose-effects, compose-modifier-system, compose-quality |

The Android source is primary for architecture, data, repository contracts, device testing, migrations, accessibility, security, review, and incremental delivery. The Compose source is specialized for Compose state, effects, layout/modifiers, auditing, and UI quality. Entire selected skill directories were copied, including their reference, asset, and evaluation files. Compose _shared and the Android shared references were retained. A small .agents/AGENTS.md points upstream skill routing links to this project's rules and installed-skill list. No scripts or plugin manifests were installed.

## Activation

1. Read project baseline documents and inspect affected code/tests.
2. Choose one or two skills whose actual trigger matches the task; do not load every skill.
3. For architecture/data changes, start with android-architecture or android-data-persistence. Add api-and-interface-design for contracts, deprecation-and-migration for approved schema/API changes, test-driven-development for new behavior and bug fixes, and android-device-testing when emulator verification is needed.
4. For UI changes, use android-ui-engineering with the narrow Compose skill: compose-architecture for screen/state structure; compose-composition-core for state, identity, and lazy lists; compose-effects for side effects; compose-modifier-system for layout/draw modifiers; compose-quality and android-accessibility for semantics/tests.
5. For performance reviews, use compose-audit to diagnose, then the routed installed skill for a fix. For general code review, use code-review-and-quality. For planning, use incremental-implementation and documentation-and-adrs.
6. Financial work follows financial-rules.md first. Reuse existing FinanceMath, validation, and UI components. Review against project rules, run relevant checks, and update documentation when behavior or architecture changes.

## Conflict resolution for this project

- Upstream Android examples favor multiple modules and Hilt. FinTracking remains one module with manual constructor injection until a separate approved decision changes that. The optional domain layer guidance in the official Android docs supports adding only meaningful use cases.
- Upstream UI examples favor Navigation 3 and sometimes MVI. Keep current Navigation Compose and MVVM/UDF; do not migrate navigation or impose a reducer.
- Compose guidance may suggest turning all one-off events into durable state, while this project currently uses a message flow. Treat event delivery as a design decision per screen, preserving existing behavior until tested changes are approved.
- Compose audit routes some findings to skills intentionally not installed, such as Navigation 3, animations, and interop. Record those as audit notes or review upstream at an approved update; do not silently install new skills.
- If examples conflict with financial invariants, project requirements win. Validate API-specific claims against the official [Android architecture](https://developer.android.com/topic/architecture/recommendations), [domain layer](https://developer.android.com/topic/architecture/domain-layer), [Compose performance](https://developer.android.com/develop/ui/compose/performance/bestpractices), and [Kotlin style](https://kotlinlang.org/docs/coding-conventions.html) references.

## Updating

Review the two approved upstream repositories, changes, licenses, new scripts, and actual skill contents. Pin new commit SHAs, copy only applicable skill directories and required supporting resources, preserve both license texts and attribution, and review the diff before committing. Recheck all relative reference links and project conflicts. Do not execute upstream installation scripts, change global configuration, or add other third-party skill sources without a new explicit request.
