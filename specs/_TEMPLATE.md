# Spec: <feature number and name>

**Release:** v0.x · **Status:** Draft / Approved by Darsh on <date> · **Branch:** `feature/<name>`

## What it does
Two or three sentences, in plain English, from the user's point of view.

## Behaviour
- Step by step: what the user does and what the app does in reply.

## Edge cases
- Unusual situations and what should happen (empty values, rounding to the paisa, dates at month end, offline, very large amounts).

## Data
- Tables and columns it reads or writes (see `docs/DATABASE.md`). Any new column needs a migration and a `DECISIONS.md` entry.

## Checks
Each check becomes an automatic test where possible, and the rest go on Darsh's phone checklist.
- [ ] Given ..., when ..., then ...

## Out of scope
- What this feature deliberately does not do.
