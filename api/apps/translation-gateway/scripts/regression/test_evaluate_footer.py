import unittest
from unittest.mock import Mock, patch

import numpy as np
from PIL import Image

from evaluate_footer import candidates, controls, evaluate, handwriting_controls, line_crop, normalize, white_margin


def readings(*texts):
    return [dict(variant=name, text=text, score=1-i/10)
            for i, (name, text) in enumerate(zip(("raw", "thin-0", "thin-1", "thin-2"), texts))]


class FooterEvaluationTest(unittest.TestCase):
    def test_normalizes_width_and_spacing_but_keeps_voicing_and_punctuation(self):
        self.assertEqual(normalize(" ｶﾞ　！"), "ガ!")
        self.assertNotEqual(normalize("が"), normalize("か"))
        self.assertNotEqual(normalize("え?"), normalize("え!"))

    def test_three_votes_can_disagree_with_highest_score(self):
        result = candidates(readings("か", "が", "が", "が"))
        self.assertEqual(result, dict(raw="か", highest="か", three="が", unanimous=""))

    def test_ties_and_missing_votes_do_not_make_consensus(self):
        for group in ([], readings("a", "a", "b", "b"), readings("", "", "a", "a")):
            self.assertFalse(candidates(group)["three"])
            self.assertFalse(candidates(group)["unanimous"])

    @patch("evaluate_footer.review")
    def test_counts_unanimous_errors_separately_from_abstentions(self, review):
        review.side_effect = [dict(readings=readings(*([t]*4))) for t in ("が", "か", "")]
        reader = Mock()
        reader.recognize.return_value = [(None, "が", .99)]
        result = evaluate(reader, [(str(i), "が", np.zeros((8, 16), np.uint8)) for i in range(3)])
        self.assertEqual(result["counts"]["padded"], dict(correct=3, wrong=0, skipped=0))
        self.assertEqual(result["counts"]["unanimous"], dict(correct=1, wrong=1, skipped=1))

    def test_controls_are_unique_and_exclude_development_crop(self):
        samples = list(controls())
        keys = {key for key, _, _ in samples}
        self.assertEqual(len(keys), 24)
        self.assertEqual(len(samples), len(keys))
        self.assertNotIn("ubunchu-ja-ch01-p04-23", keys)
        self.assertTrue(all(normalize(label) and crop.size for _, label, crop in samples))

    def test_manual_lines_are_separate_from_both_previous_sets(self):
        samples = list(handwriting_controls())
        keys = {key for key, _, _ in samples}
        self.assertEqual(len(keys), 11)
        self.assertEqual(len(samples), len(keys))
        self.assertTrue(keys.isdisjoint(key for key, _, _ in controls()))
        self.assertFalse(any("ch01-p04" in key for key in keys))
        self.assertTrue(all(normalize(label) and crop.ndim == 2 for _, label, crop in samples))

    def test_padding_preserves_ink_and_uses_height_on_both_axes(self):
        gray = np.zeros((10, 50), dtype=np.uint8)
        padded = white_margin(gray)
        self.assertEqual(padded.shape, (14, 54))
        np.testing.assert_array_equal(padded[2:-2, 2:-2], gray)
        self.assertEqual(np.count_nonzero(padded == 255), padded.size - gray.size)

    def test_manual_crop_outside_page_fails_instead_of_adding_pixels(self):
        page = Image.new("L", (3, 5))
        for rect in ((0, 0, 4, 5), (-1, 1, 3, 4), (1, 1, 1, 4)):
            with self.assertRaises(ValueError):
                line_crop(page, rect)
