import unittest
from tempfile import TemporaryDirectory
from unittest.mock import patch
from pathlib import Path

import numpy as np

from semantic_review import build_mask, composite, verify_weights, mask_risk, reconstruction_risk, review


class SemanticReviewTest(unittest.TestCase):
    def setUp(self):
        self.image = np.full((160, 160, 3), 255, np.uint8)
        self.target = np.zeros((160, 160), bool)
        self.target[20:100, 20:120] = True
        self.other = np.zeros_like(self.target)
        self.score = np.zeros(self.target.shape, np.float32)
        self.score[45:94, 60:69] = .99

    def mask(self):
        return build_mask(self.image, self.score, self.target, self.other, 7)

    def test_hybrid_skips_both_models_when_baseline_already_handled_region(self):
        sample = self.image, self.target, self.other, (0, 0, 160, 160), (0, 0)
        with TemporaryDirectory() as folder, patch("semantic_review.window", return_value=sample):
            work = Path(folder)
            (work / "page.json.metrics.json").write_text(
                '{"file":"page.png","missing":1,"missingIndices":[1]}')
            row = review(None, "page", 0, work, 5, work)
            self.assertEqual(row["decision"], "baseline")
            self.assertEqual(row["changed"], 0)

    def test_hybrid_rejects_colour_multiple_blocks_and_long_strips(self):
        mask = self.mask()
        self.assertIsNone(mask_risk(self.image, mask))
        self.image[mask] = (225, 45, 30)
        self.assertEqual(mask_risk(self.image, mask), "colour")
        self.image[:] = 255
        self.assertEqual(mask_risk(self.image, mask | np.roll(mask, 60, axis=1)), "multiple")
        self.assertEqual(mask_risk(np.zeros((30, 300, 3), np.uint8), np.ones((30, 300), bool)), "strip")

    def test_hybrid_rejects_protected_pixels_and_invented_texture(self):
        mask = self.mask()
        result = self.image.copy()
        result[mask] = 245
        self.assertIsNone(reconstruction_risk(self.image, result, mask, self.other))
        self.assertEqual(reconstruction_risk(self.image, result, mask, mask), "outside")
        result[::4, :, :][mask[::4]] = 0
        self.assertEqual(reconstruction_risk(self.image, result, mask, self.other), "texture")

    def test_stroke_can_grow_to_include_its_outline(self):
        mask = self.mask()
        self.assertTrue(mask[50, 57])
        self.assertFalse(mask[50, 20])

    def test_neighbour_and_frame_cannot_be_crossed(self):
        self.image[95:98] = 0
        self.other[:, 71:] = True
        mask = self.mask()
        self.assertTrue(mask[90, 61])
        self.assertFalse(mask[95:].any())
        self.assertFalse(mask[:, 71:].any())

    def test_component_mainly_outside_target_is_not_selected(self):
        self.score[:] = 0
        self.score[30:60, 110:150] = .9
        self.assertFalse(self.mask().any())

    def test_unselected_face_strokes_stay_untouched(self):
        self.image[62:79, 72:76] = 0
        mask = self.mask()
        self.assertFalse(mask[62:79, 72:76].any())

    def test_complete_mostly_detected_stroke_without_growing_through_frame(self):
        self.image[45:100, 60:69] = 0
        self.image[97:100] = 0
        mask = build_mask(self.image, self.score, self.target, self.other, 0)
        self.assertTrue(mask[96, 61])
        self.assertFalse(mask[97:].any())

    def test_a_vertical_frame_is_protected_even_at_high_confidence(self):
        self.image[:, 63:66] = 0
        self.assertFalse(self.mask()[:, 63:66].any())

    def test_paste_is_pixel_exact_outside_mask(self):
        mask = self.mask()
        result = composite(self.image, np.zeros_like(self.image), mask)
        np.testing.assert_array_equal(result[~mask], self.image[~mask])
        self.assertFalse(result[mask].any())
        self.assertTrue(self.image.all())

    def test_no_suggestion_without_semantic_evidence(self):
        self.score[:] = .15
        self.assertFalse(self.mask().any())

    def test_non_finite_output_is_rejected(self):
        self.score[20, 50] = np.nan
        with self.assertRaises(ValueError):
            self.mask()

    def test_rejects_unverified_weights_before_session_creation(self):
        with self.assertRaises(ValueError):
            verify_weights(Path(__file__), "0" * 64)


if __name__ == "__main__":
    unittest.main()
