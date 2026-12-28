# 1. Record architecture decisions

Status: Accepted

## Context

Decisions that shape the codebase were scattered over KDoc, commit messages and pull requests. A newcomer could not tell which rules are deliberate and which are accidents.

## Decision

Keep one short record per significant decision in `doc/architecture/adr/`, numbered, in the form Context / Decision / Consequences. A record is never rewritten: a later decision supersedes it and links back.

## Consequences

Each ADR names the code that enforces it, so the record and the build cannot drift apart silently. Reversing a decision means writing a new ADR, which forces the trade-off to be stated.
