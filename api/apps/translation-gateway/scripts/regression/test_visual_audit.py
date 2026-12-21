import unittest

import numpy as np

from visual_audit import crop_rect, ink_groups, inspect, long_strokes, typography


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

    def test_groups_use_original_connectivity_before_clipping(self):
        np.fill_diagonal(self.page[10:26, 10:26], 0)
        self.page[40:44, 25:40] = 0
        self.page[60:65, 40:50] = 0
        total, _, groups, _, _ = inspect(self.page, self.page, long_strokes(self.page),
                                          self.polygon, [self.line], 12, details=True)
        # Diagonal crosses OCR, second blob extends under the new text, third is fully visible.
        self.assertEqual(np.bincount(groups.ravel())[1:].tolist(), [6, 32, 50])
        self.assertEqual(total, np.count_nonzero(groups))

    def test_page_edge_is_not_an_isolated_letter(self):
        self.page[0:5, 60:70] = 0
        groups = ink_groups(self.page, np.ones_like(self.page, dtype=bool), self.page == 0)
        self.assertEqual(np.count_nonzero(groups == 1), 50)
        self.assertFalse(np.any(groups == 3))

    def test_erased_half_does_not_turn_into_an_intact_component(self):
        self.page[60:65, 40:50] = 0
        after = self.page.copy()
        after[60:65, 45:50] = 255
        total, _, groups, _, _ = inspect(self.page, after, long_strokes(self.page),
                                          self.polygon, [], 12, details=True)
        self.assertEqual(total, 25)
        self.assertEqual(np.count_nonzero(groups == 2), 25)
