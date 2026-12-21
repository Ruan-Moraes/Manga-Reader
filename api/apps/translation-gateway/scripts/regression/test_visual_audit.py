import unittest

import numpy as np

from visual_audit import crop_rect, inspect, long_strokes, typography


class VisualAuditTest(unittest.TestCase):
    def setUp(self):
        self.page = np.full((100, 100), 255, dtype=np.uint8)
        self.polygon = [[.2, .2], [.8, .2], [.8, .8], [.2, .8]]
        self.line = dict(x=35, y=30, width=30, height=15, hyphen=False)

    def measure(self, after):
        return inspect(self.page, after, long_strokes(self.page), self.polygon, [self.line], 12)

    def test_counts_only_inserted_hyphens_and_compares_widths(self):
        short = dict(self.line, width=6, hyphen=True)
        self.assertEqual(typography([short, self.line, short]), (.2, 2, False))
        self.assertEqual(typography([short, short]), (1, 2, True))
        self.assertEqual(typography([self.line]), (1, 0, False))

    def test_excludes_ink_under_new_lines_and_outside_polygon(self):
        self.page[31:40, 40:60] = 0
        self.page[12:16, 40:70] = 0
        self.page[60:65, 40:50] = 0
        self.assertEqual(self.measure(self.page), (50, 0))
        self.assertEqual(self.measure(np.full_like(self.page, 255)), (0, 0))

    def test_broken_border_is_separate_from_residual_ink(self):
        self.page[10:90, 25] = 0
        self.assertEqual(self.measure(self.page), (0, 0))
        after = self.page.copy()
        after[35:45, 25] = 255
        self.assertEqual(self.measure(after), (0, 10))

    def test_crop_contains_expanded_lines_and_clips_to_page(self):
        line = dict(self.line, x=-2, width=120)
        self.assertEqual(crop_rect(self.polygon, [line], (100, 100), 5), (0, 15, 100, 86))
