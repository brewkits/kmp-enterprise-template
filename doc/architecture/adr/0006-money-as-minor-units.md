# 6. Money is integer minor units

Status: Accepted

## Context

Floating-point money accumulates rounding errors (10 × 185.20 ≠ 1852.00). A bare integer has its own trap: 1000 is ten dollars, a thousand yen or one dinar.

## Decision

`Money` is a `Long` of minor units together with its `Currency`, end to end: storage and wire format (`amountMinor` + `currency`), arithmetic, parsing user input (`Money.parseOrNull`) and formatting, none of which goes through a floating-point value. `Currency` knows its number of decimals from ISO 4217 (0, 2, 3 or 4). Arithmetic and comparison throw when currencies differ or the result does not fit in a `Long`.

## Consequences

Totals always add up; a bill split assigns leftover minor units explicitly. There is no conversion between currencies: that needs a rate and a rounding rule from the backend. Prices the API sends as JSON numbers enter through `Money.ofMajor`, once, where the response is read.
