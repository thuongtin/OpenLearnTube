#!/usr/bin/env python3
"""Score paired OpenLearnTube observations locally; no participant rows in output."""
import argparse
from collections import Counter
import csv
from decimal import Decimal
import io
import json
from pathlib import Path
import re
import sys

FIELDS = ["slot", "consent", "day1", "day1_seconds", "day1_help", "day2", "day2_help"]
SLOTS = {f"S{i:02d}" for i in range(1, 6)}
DAY1 = {"pending", "saved", "not_saved", "source_unavailable", "not_measured"}
DAY2 = {"pending", "found", "not_found", "source_unavailable", "no_show",
        "not_measured", "not_applicable"}
HELP = {"yes", "no"}
LIMIT = Decimal("180")


class Invalid(ValueError):
    """The input does not meet the prospective observation protocol."""


def parse(text):
    table = csv.reader(io.StringIO(text, newline=""), strict=True)
    if next(table, None) != FIELDS:
        raise Invalid("Use the exact template header, without extra columns.")
    rows, seen = [], set()
    for i, fields in enumerate(table, 1):
        if len(fields) != len(FIELDS):
            raise Invalid(f"Observation row {i}: wrong number of fields.")
        row = dict(zip(FIELDS, fields))
        slot, consent, d1, seconds, h1, d2, h2 = fields

        def require(condition, message):
            if not condition:
                raise Invalid(f"Observation row {i}: {message}.")

        require(slot in SLOTS and slot not in seen, "unknown or duplicate slot")
        seen.add(slot)
        require(consent in {"pending", "consented", "withdrawn"}, "invalid consent state")
        if consent != "consented":
            require(not any(fields[2:]), "remove all observations for this consent state")
            rows.append(row)
            continue
        require(d1 in DAY1 and d2 in DAY2, "invalid session state")
        if d1 == "saved":
            require(re.fullmatch(r"[0-9]{1,5}(?:\.[0-9]{1,3})?", seconds) is not None,
                    "record a positive duration to at most three decimal places")
            require(Decimal(seconds) > 0, "record a positive duration")
            require(d2 != "not_applicable", "a saved card has a follow-up outcome")
        else:
            require(not seconds, "leave the duration blank unless saved")
            require(d2 == ("pending" if d1 == "pending" else "not_applicable"),
                    "follow-up must match availability of a correctly saved card")
        require(h1 in HELP if d1 in {"saved", "not_saved"} else not h1,
                "record assistance only for an observed day-one outcome")
        require(h2 in HELP if d2 in {"found", "not_found"} else not h2,
                "record assistance only for an observed day-two outcome")
        rows.append(row)
    if seen != SLOTS:
        raise Invalid("Use all five slots, with no duplicates.")
    return rows


def score(rows):
    consent_counts = Counter(row["consent"] for row in rows)
    day1_counts = Counter(row["day1"] for row in rows if row["day1"])
    day2_counts = Counter(row["day2"] for row in rows if row["day2"])
    first = {
        row["slot"] for row in rows
        if row["day1"] == "saved" and row["day1_help"] == "no"
        and Decimal(row["day1_seconds"]) <= LIMIT
    }
    second = {
        row["slot"] for row in rows if row["day2"] == "found" and row["day2_help"] == "no"
    }
    pending = sum(
        row["consent"] == "pending"
        or row["day1"] == "pending" or row["day2"] == "pending"
        for row in rows
    )
    paired = len(first & second)
    if consent_counts["pending"] == 5:
        status = "not_measured"
    elif pending:
        status = "in_progress"
    else:
        status = "meets_threshold" if paired >= 4 else "below_threshold"
    summary = {
        "status": status, "planned_cohort": 5, "threshold": 4,
        "pending_slots": pending, "day1_on_time_unassisted": len(first),
        "day2_found_unassisted": len(second), "same_people_both": paired,
        "consent_counts": dict(consent_counts), "day1_outcomes": dict(day1_counts),
        "day2_outcomes": dict(day2_counts),
    }
    return summary


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("observations", type=Path, help="Private CSV using the blank template")
    args = parser.parse_args()
    try:
        with args.observations.open("rb") as file:
            raw = file.read(8193)
        if len(raw) > 8192:
            raise Invalid("Observation file exceeds the template size limit.")
        result = score(parse(raw.decode("utf-8-sig")))
    except (OSError, UnicodeError, csv.Error):
        print("Input is not a readable UTF-8 CSV.", file=sys.stderr)
        return 2
    except Invalid as error:
        print(error, file=sys.stderr)
        return 2
    print(json.dumps(result, ensure_ascii=True, sort_keys=True))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
