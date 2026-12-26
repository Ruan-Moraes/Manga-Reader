import unittest
from unittest.mock import Mock

import numpy as np

from evaluate_geometry import compare
from line_geometry import straighten


class LineGeometryTest(unittest.TestCase):
    def test_levels_sloped_and_bowed_rows_without_losing_marks(self):
        axis = np.linspace(-1, 1, 120)
        for expected, trend in (("slope", .2*axis), ("curve", .3*axis**2)):
            with self.subTest(expected):
                gray = np.full((40, 120), 255, np.uint8)
                for x, shift in enumerate(np.rint(40*trend).astype(int)):
                    if x % 12 < 9:
                        gray[14+shift:24+shift, x] = 0
                gray[0, 1] = 71
                gray[-1, -2] = 161
                original = gray.copy()
                result, kind = straighten(gray)
                self.assertEqual(kind, expected)
                np.testing.assert_array_equal(gray, original)
                self.assertGreater((result == 0).sum(axis=1).max(), 80)
                for a, b in zip(gray.T, result.T, strict=True):
                    np.testing.assert_array_equal(a[a != 255], b[b != 255])

    def test_leaves_blank_vertical_sparse_and_level_crops_alone(self):
        gray = np.full((40, 120), 255, np.uint8)
        for area in (np.s_[:0], np.s_[2:38, 10:15], np.s_[10:31, :]):
            gray.fill(255)
            gray[area] = 0
            for crop in (gray, gray.T):
                result, kind = straighten(crop)
                self.assertEqual(kind, "unchanged")
                self.assertIs(result, crop)

    def test_unchanged_line_only_runs_once(self):
        read = Mock(return_value="が")
        result = compare(read, [("sample", "が", np.full((10, 50), 255, np.uint8))])
        read.assert_called_once()
        self.assertEqual((result["correct_before"], result["correct_after"]), (1, 1))
