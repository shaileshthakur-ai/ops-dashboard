---
name: harden
description: Takes a ticket path and runs the auditor, then the fixer, then the verifier in that order, to implement a validation or hardening ticket.
---

# Harden

Invoke with `/harden <ticket path>`, for example `/harden docs/tickets/TODO-232.md`.

The argument is the path to the ticket file, relative to the repository root. If no
path is given, stop and ask for one.

## Preconditions

- You are at the root of the ops-dashboard repository (`pom.xml` and `package.json`
  are both present).
- The ticket file exists and has acceptance criteria.
- `node_modules/` exists. If not, run `npm install` first and say so.
- The working tree is clean, or any existing changes are ones the user has said to
  build on. Do not stash or discard anything.

## Steps

Run the three agents in order. Each one depends on the output of the one before, so
do not start the next until the previous one has reported.

1. **auditor** (read-only). Give it the ticket path. It returns a table of every
   request input that reaches a query, what is validated today, and what bad input
   does. It also lists the existing tests that document the unchecked behaviour.
2. **fixer**. Give it the ticket path and the auditor's table. It changes production
   code under `src/main` only and compiles with `./mvnw -q compile`. It does not run
   the test suites and it does not touch tests. Tests that document the old behaviour
   are expected to fail at this point.
3. **verifier**. Give it the ticket path and the fixer's report. It updates the tests
   that document the old behaviour, adds tests for each acceptance criterion, and runs
   both suites. It does not change production code.

After the verifier reports, run both suites once more yourself to confirm the counts it
gives. Then report.

## Constraints

- Never change `pom.xml`. It is frozen, and a change needs a CHG ticket. If the ticket
  needs a dependency, stop and report that instead.
- Never add npm or Maven dependencies.
- Never delete a test to make a run pass. If a test fails for a reason the verifier
  cannot explain, report it with the output and do not change the test.
- If an agent reports an ambiguity in the ticket, do not guess. List it under open
  questions in the final report.
- Raising the release-check baselines is a separate step. Mention in the report
  whether the Java or Jest count went up, so the user can run `/release-check` or
  update the baseline.

## Output format

Give the user three summaries, one per agent, each under ten lines, then the final
section below.

```
Auditor: <under ten lines>
Fixer:   <under ten lines>
Verifier: <under ten lines>

Suites:  Java <n> run, <f> failures, <e> errors  |  Jest <n> passed, <t> total
Open questions: <one line each, or "none">
```
