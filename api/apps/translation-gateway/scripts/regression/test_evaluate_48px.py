from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from evaluate_48px import agreement, checked, decode, evaluate


class Model48Test(unittest.TestCase):
    def test_decode_stops_at_end_and_keeps_spaces(self):
        self.assertEqual(decode([0, 1, 2, 3, 4, 1], ["<S>", "か", "<SP>", "が", "</S>"]), "か が")

    def test_rejects_unexpected_model_before_inference(self):
        with TemporaryDirectory() as folder:
            path = Path(folder) / "weights"
            path.write_bytes(b"invalid")
            with self.assertRaises(ValueError):
                checked(path, "0"*64)

    def test_agreement_counts_shared_errors_and_skips_empty_or_disagreeing_pairs(self):
        rows = evaluate(str, [("a", "カ", "ｶ"), ("b", "が", "か"), ("c", "文", ""), ("d", "え", "え")])
        self.assertEqual(rows["counts"], dict(correct=2, wrong=1, skipped=1))
        other = [dict(key=r["key"], expected=r["expected"], proposed=dict(raw=t))
                 for r, t in zip(rows["rows"], ["カ", "か", "", "へ"], strict=True)]
        self.assertEqual(agreement(rows["rows"], other[::-1]), dict(correct=1, wrong=1, skipped=2))
        for invalid in (other[:-1], other + other[:1], [dict(other[0], expected="ク"), *other[1:]]):
            with self.assertRaises(ValueError):
                agreement(rows["rows"], invalid)
