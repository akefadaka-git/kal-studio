import unittest
from package_webu import build_package


class PackageWebuTest(unittest.TestCase):
    def setUp(self):
        self.manifest = {
            "books": [
                {"code": "GEN", "name": "Genesis", "order": 1, "testament": "OT"},
                {"code": "EXO", "name": "Exodus", "order": 2, "testament": "OT"},
            ]
        }

    def test_rejects_non_66_book_manifest(self):
        with self.assertRaisesRegex(ValueError, "66 Protestant-canon"):
            build_package([], self.manifest, "a" * 64)

    def test_rejects_unknown_book_names(self):
        manifest = {"books": [
            {"code": f"B{i:02d}", "name": f"Book {i}", "order": i, "testament": "OT" if i <= 39 else "NT"}
            for i in range(1, 67)
        ]}
        with self.assertRaisesRegex(ValueError, "Unknown source book"):
            build_package([{"book": "Not a Bible book", "chapter": 1, "verse": 1, "text": "x"}], manifest, "a" * 64)


if __name__ == "__main__":
    unittest.main()
