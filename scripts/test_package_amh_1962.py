import unittest
from package_amh_1962 import DISPLAY_NAME, PRINTED_EDITION, RIGHTS_VERIFIED, RIGHTS_STATUS, parse_usfm, reconcile_source_rows

NAMES = {"MAT": "Matthew"}
ORDERS = {"MAT": 40}

class UsfmParserTests(unittest.TestCase):
    def parse(self, source):
        return parse_usfm(source.encode("utf-8"), NAMES, ORDERS)

    def test_edition_display_and_source_dates_use_the_correct_calendars(self):
        self.assertEqual("አዲስ ኪዳን — 1954 ዓ.ም.", DISPLAY_NAME)
        self.assertEqual("1962 እ.አ.አ.", PRINTED_EDITION)
        self.assertTrue(RIGHTS_VERIFIED)
        self.assertEqual("PUBLISHED_NON_COMMERCIAL_PERMISSION", RIGHTS_STATUS)

    def test_inline_verse_markers_are_parsed_without_line_boundaries(self):
        rows = self.parse("\\id MAT\\c 1\\p \\v 1 First verse. \\v 2 Second verse. \\q1 \\v 3 Third verse.")
        self.assertEqual([1, 2, 3], [row["verseNumber"] for row in rows])
        self.assertEqual(["First verse.", "Second verse.", "Third verse."], [row["text"] for row in rows])

    def test_verse_range_is_preserved_as_one_source_reference(self):
        rows = self.parse("\\id MAT\\c 1\\v 1-2 Combined source text.\\v 3 Next verse.")
        self.assertEqual((1, 2), (rows[0]["verseNumber"], rows[0]["verseEndNumber"]))
        self.assertEqual("Combined source text.", rows[0]["text"])
        self.assertEqual(3, rows[1]["verseNumber"])
        self.assertNotIn("verseEndNumber", rows[1])

    def test_inline_chapter_marker_resets_verse_context(self):
        rows = self.parse("\\id MAT\\c 1\\v 1 Chapter one. \\c 2\\v 1 Chapter two.")
        self.assertEqual([(1, 1), (2, 1)], [(r["chapter"], r["verseNumber"]) for r in rows])

    def test_reconciliation_rejects_overlapping_ranges(self):
        rows = self.parse("\\id MAT\\c 1\\v 1-2 First.\\v 2 Duplicate overlap.")
        with self.assertRaises(SystemExit):
            reconcile_source_rows(rows, NAMES)

    def test_reconciliation_accepts_non_overlapping_bridge(self):
        rows = self.parse("\\id MAT\\c 1\\v 1-2 Combined.\\v 3 Next.")
        self.assertEqual(2, reconcile_source_rows(rows, NAMES))

if __name__ == "__main__":
    unittest.main()
