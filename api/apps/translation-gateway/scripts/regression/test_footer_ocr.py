from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import Mock

import numpy as np

from footer_ocr import MODEL, local_reader, review, variants


class FooterOcrTest(unittest.TestCase):
    def test_no_inference_on_blank_or_lower_corner_strokes_alone(self):
        reader = Mock()
        gray = np.full((20, 40), 255, np.uint8)
        self.assertEqual(review(reader, gray)["readings"], [])
        gray[-5:, :3] = gray[-4:, -3:] = 0
        self.assertEqual(review(reader, gray)["readings"], [])
        reader.recognize.assert_not_called()

    def test_preserves_original_and_small_marks_when_isolating_corners(self):
        gray = np.full((20, 40), 255, np.uint8)
        gray[-5:, :3] = gray[2, 12] = gray[-5:, 20:23] = 0
        before = gray.copy()
        images = dict(variants(gray))
        np.testing.assert_array_equal(before, gray)
        np.testing.assert_array_equal(images["raw"], gray)
        isolated = images["thin-0"]
        self.assertEqual(isolated[(17+4)*3+1, (1+4)*3+1], 255)
        self.assertEqual(isolated[(2+4)*3+1, (12+4)*3+1], 0)
        self.assertEqual(isolated[(17+4)*3+1, (21+4)*3+1], 0)

    def test_disagreement_keeps_all_readings_even_with_high_scores(self):
        reader = Mock()
        reader.recognize.side_effect = [[(None, text, .999)] for text in ("が", "か", "か")] + [[]]
        gray = np.full((20, 40), 255, np.uint8)
        gray[5:10, 10:15] = 0
        result = review(reader, gray)
        self.assertTrue(result["disagreement"])
        self.assertEqual([r["text"] for r in result["readings"]], ["が", "か", "か", ""])

    def test_unexpected_weights_rejected_before_loading(self):
        with TemporaryDirectory() as folder:
            (Path(folder) / MODEL).write_bytes(b"invalid")
            with self.assertRaises(ValueError):
                local_reader(Path(folder))
