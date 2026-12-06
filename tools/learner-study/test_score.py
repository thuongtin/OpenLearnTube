"""Synthetic records only. These are not learner outcomes."""
import csv
import io
from pathlib import Path
import subprocess
import sys
import unittest

from score import FIELDS, Invalid, parse, score

HERE = Path(__file__).resolve().parent


def make(*entries):
    data = io.StringIO()
    out = csv.writer(data)
    out.writerow(FIELDS)
    for i, attrs in enumerate(entries, 1):
        out.writerow([f"S{i:02d}", *attrs])
    return data.getvalue()


PASS = ("consented", "saved", "180.000", "no", "found", "no")
NO_SHOW = ("consented", "saved", "120", "no", "no_show", "")
LATE = ("consented", "saved", "180.001", "no", "found", "no")
EARLY = ("consented", "saved", "117.5", "no", "found", "no")
IN_PROGRESS = ("consented", "saved", "120", "no", "pending", "")
WITHDRAWN = ("withdrawn", "", "", "", "", "")


class LearnerStudyTest(unittest.TestCase):
    def test_blank_has_no_verdict(self):
        text = (HERE/"template.csv").read_text()
        result = score(parse(text))
        self.assertEqual(result["status"], "not_measured")
        self.assertEqual(result["pending_slots"], 5)
        completed = subprocess.run([sys.executable, str(HERE/"score.py"), str(HERE/"template.csv")],
                                   check=True, capture_output=True, text=True)
        self.assertIn('"not_measured"', completed.stdout)
        self.assertNotIn("S01", completed.stdout)

    def test_four_same_slots_and_boundary(self):
        result = score(parse(make(PASS, PASS, PASS, EARLY, NO_SHOW)))
        self.assertEqual((result["planned_cohort"], result["same_people_both"]), (5, 4))
        self.assertEqual(result["status"], "meets_threshold")

    def test_two_different_sets_of_four_fail(self):
        result = score(parse(make(PASS, PASS, PASS, NO_SHOW, LATE)))
        self.assertEqual([result["day1_on_time_unassisted"], result["day2_found_unassisted"],
                          result["same_people_both"]], [4, 4, 3])
        self.assertEqual(result["status"], "below_threshold")

    def test_above_180_not_rounded_into_pass(self):
        result = score(parse(make(PASS, PASS, PASS, LATE, NO_SHOW)))
        self.assertEqual(result["same_people_both"], 3)
        self.assertEqual(result["status"], "below_threshold")

    def test_assistance_on_either_day_does_not_count(self):
        helped_first = ("consented", "saved", "80", "yes", "found", "no")
        helped_second = ("consented", "saved", "80", "no", "found", "yes")
        result = score(parse(make(PASS, PASS, PASS, helped_first, helped_second)))
        self.assertEqual(result["same_people_both"], 3)
        self.assertEqual(result["status"], "below_threshold")

    def test_pending_even_when_four_have_completed(self):
        result = score(parse(make(PASS, PASS, PASS, PASS, IN_PROGRESS)))
        self.assertEqual(result["same_people_both"], 4)
        self.assertEqual(result["status"], "in_progress")

    def test_withdrawn_slot_keeps_denominator_and_no_observations(self):
        result = score(parse(make(PASS, PASS, PASS, PASS, WITHDRAWN)))
        self.assertEqual(result["same_people_both"], 4)
        self.assertEqual(result["status"], "meets_threshold")
        self.assertEqual(result["planned_cohort"], 5)
        self.assertEqual(result["consent_counts"]["withdrawn"], 1)
        with self.assertRaises(Invalid):
            parse(make(PASS, PASS, PASS, PASS, ("withdrawn", *PASS[1:])))

    def test_missing_or_duplicate_slot_or_extra_personal_column_rejected(self):
        good = make(PASS, PASS, PASS, PASS, NO_SHOW)
        for invalid in (make(PASS, PASS, PASS, PASS), good.replace("S05", "S01"),
                        good.replace("day2_help", "day2_help,email")):
            with self.subTest(invalid=invalid):
                with self.assertRaises(Invalid):
                    parse(invalid)

    def test_source_failures_kept_in_observation(self):
        unavailable = ("consented", "source_unavailable", "", "", "not_applicable", "")
        day2_source = ("consented", "saved", "91", "no", "source_unavailable", "")
        result = score(parse(make(PASS, PASS, PASS, unavailable, day2_source)))
        self.assertEqual(result["day1_outcomes"]["source_unavailable"], 1)
        self.assertEqual(result["day2_outcomes"]["source_unavailable"], 1)
        self.assertEqual(result["same_people_both"], 3)

    def test_cannot_claim_follow_up_without_saved_card(self):
        invalid = ("consented", "not_saved", "", "no", "found", "no")
        with self.assertRaises(Invalid):
            parse(make(PASS, PASS, PASS, PASS, invalid))

    def test_no_help_data_without_observable_outcome(self):
        invalid = ("consented", "saved", "150", "no", "no_show", "no")
        with self.assertRaises(Invalid):
            parse(make(PASS, PASS, PASS, PASS, invalid))


if __name__ == "__main__":
    unittest.main()
