# 6. Money is integer minor units

Status: Accepted

## Context

Floating-point money accumulates rounding errors (10 × 185.20 ≠ 1852.00).

## Decision

`Money` wraps a `Long` of cents end to end: storage, wire format (`amountMinor`), arithmetic and parsing user input (`Money.parseOrNull`, which never goes through a floating-point value). Only formatting for display is locale-aware.

## Consequences

Totals always add up; a bill split assigns leftover cents explicitly. Currencies with other minor-unit sizes need a currency-aware scale before they are added.
