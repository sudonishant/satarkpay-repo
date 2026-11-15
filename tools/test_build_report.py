import hashlib
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_report


class BuildReportTests(unittest.TestCase):
    def test_sha256_returns_full_digest(self):
        with tempfile.TemporaryDirectory() as tmp:
            file_path = Path(tmp) / "sample.bin"
            file_path.write_bytes(b"satarkpay test")
            expected = hashlib.sha256(b"satarkpay test").hexdigest()
            self.assertEqual(build_report.sha256(file_path), expected)
            self.assertEqual(len(build_report.sha256(file_path)), 64)

    def test_annexure_uses_full_current_file_fingerprints(self):
        original_case, original_raw = build_report.CASE, build_report.RAW
        try:
            with tempfile.TemporaryDirectory() as tmp:
                root = Path(tmp)
                case = root / "case"
                raw = root / "raw"
                (case / "crops_full").mkdir(parents=True)
                raw.mkdir()
                crop = case / "crops_full" / "shot.jpg"
                source = raw / "shot.jpg"
                crop.write_bytes(b"cropped bytes")
                source.write_bytes(b"source bytes")
                build_report.CASE = case
                build_report.RAW = raw
                row = build_report.annexure_rows()[0]
                self.assertEqual(row["sha256_crop"], hashlib.sha256(b"cropped bytes").hexdigest())
                self.assertEqual(row["sha256_original"], hashlib.sha256(b"source bytes").hexdigest())
                self.assertEqual(len(row["sha256_crop"]), 64)
                self.assertEqual(len(row["sha256_original"]), 64)
        finally:
            build_report.CASE, build_report.RAW = original_case, original_raw

    def test_complaint_outputs_are_drafts_not_chain_of_custody_claims(self):
        facts = {
            "case_id": "TEST-LOCAL",
            "victim": {"district": "Patna", "state": "Bihar", "name_note": "user-entered"},
            "losses": [{
                "amount": 100, "app": "UPI app", "paid_to": "sample recipient",
                "txn_id": "T123456789012345", "utr": "UTR123456", "date_visible": "noted by user"
            }],
            "visible_loss_total": 100,
            "demanded_total_approx": 0,
            "scam_patterns": [],
            "immediate_actions": []
        }
        entities = {"upi_ids": [], "utrs": [], "txn_ids": [], "shortlinks": [], "links": []}
        markdown = build_report.complaint_md(facts, entities, [])
        html = build_report.complaint_email_html(facts, entities, [])
        for output in (markdown, html):
            self.assertIn("DRAFT", output)
            self.assertIn("not", output.lower())
            self.assertIn("chain of custody", output.lower())
            self.assertIn("authentic", output.lower())


if __name__ == "__main__":
    unittest.main()
