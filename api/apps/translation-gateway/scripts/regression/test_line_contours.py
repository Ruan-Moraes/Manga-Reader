import unittest

import numpy as np

from line_contours import isolate_and_straighten, without_contours


class LineContoursTest(unittest.TestCase):
    def setUp(self):
        self.gray = np.full((40, 100), 255, np.uint8)

    def test_removes_edge_and_fringe_only_on_copy(self):
        self.gray[:2, 10:90] = 0
        self.gray[2, 10:90] = 190
        self.gray[3, 30:32] = 0
        self.gray[6:31, 35:40] = 0
        original = self.gray.copy()
        isolated, kind = without_contours(self.gray)
        self.assertEqual(kind, "contour")
        np.testing.assert_array_equal(self.gray, original)
        self.assertTrue(np.all(isolated[:2] == 255))
        self.assertEqual(isolated[2, 12], 255)
        self.assertEqual(isolated[2, 30], 190)
        np.testing.assert_array_equal(isolated[3:], original[3:])

    def test_preserves_glyph_joined_to_contour_and_small_marks(self):
        self.gray[-2:, :] = 0
        self.gray[15:, 30:34] = 0
        self.gray[:3, 5:10] = 0
        self.gray[5:7, 23:60] = 0
        image, kind = without_contours(self.gray)
        self.assertEqual(kind, "unchanged")
        self.assertIs(image, self.gray)

    def test_does_not_remove_thin_fork_at_edge(self):
        self.gray[0, 10:90] = 0
        self.gray[1:3, 40] = 0
        self.gray[2, 40:65] = 0
        self.assertEqual(without_contours(self.gray)[1], "unchanged")

    def test_isolation_can_leave_no_geometry_to_correct(self):
        self.gray[-1, :] = 0
        image, kind = isolate_and_straighten(self.gray)
        self.assertEqual(kind, "contour")
        self.assertTrue(np.all(image == 255))
