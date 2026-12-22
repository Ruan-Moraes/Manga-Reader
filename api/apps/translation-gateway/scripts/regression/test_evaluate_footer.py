import unittest
from unittest.mock import Mock, patch

import numpy as np

from evaluate_footer import candidates, controls, evaluate, normalize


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
