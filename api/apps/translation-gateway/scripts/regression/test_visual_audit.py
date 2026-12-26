import json
import unittest

import numpy as np

from visual_audit import crop_rect, detail_rect, intact_components, ink_groups, inspect, long_strokes, mixed_footer, typography


class VisualAuditTest(unittest.TestCase):
    def test_intact_boxes_use_page_coordinates_and_diagonal_neighbors(self):
        groups = np.array([[3, 0, 3, 0], [0, 0, 0, 0], [3, 2, 1, 1], [0, 3, 0, 0]], np.uint8)
        self.assertEqual(intact_components(groups, 7, 20), [
            dict(x=7, y=22, width=2, height=2, pixels=2),
            dict(x=7, y=20, width=1, height=1, pixels=1),
            dict(x=9, y=20, width=1, height=1, pixels=1)])
        self.assertEqual(intact_components(groups[:, 2:][1:], 0, 0), [])

    def test_detail_clips_to_page(self):
        box = dict(x=2, y=50, width=4, height=10)
        self.assertEqual(detail_rect(box, (100, 64)), (0, 26, 30, 64))

    def setUp(self):
        self.page = np.full((100, 100), 255, dtype=np.uint8)
        self.polygon = [[.2, .2], [.8, .2], [.8, .8], [.2, .8]]
        self.line = dict(x=35, y=30, width=30, height=15, hyphen=False)

    def test_footer_requires_nearby_erased_and_surviving_marks_clear_of_translation(self):
        def detected(after, bottom=55):
            return mixed_footer(self.page, after, (10, 10, 80, 60), 20, bottom)

        for x in (15, 27, 39):
            self.page[65:76, x:x+8] = 0
        after = self.page.copy()
        after[65:76, 15:23] = 255
        self.assertEqual(json.loads(json.dumps(detected(after))), [13, 65, 49, 77])
        self.assertFalse(detected(after, 69))
        self.assertFalse(detected(self.page))
        self.assertFalse(detected(np.full_like(after, 255)))
        self.page[65:76, 39:47] = after[65:76, 39:47] = 255
        self.page[65:76, 70:78] = after[65:76, 70:78] = 0
        self.assertFalse(detected(after))

    def test_footer_keeps_late_marks_and_excludes_an_unrelated_group(self):
        for x in (2, 14, 26, 38, 78):
            self.page[64:76, x:x+8] = 0
        after = self.page.copy()
        after[64:76, 2:10] = 255
        after[64:76, 78:86] = 255
        self.assertEqual(mixed_footer(self.page, after, (0, 10, 100, 60), 20, 55), (0, 64, 48, 77))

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
