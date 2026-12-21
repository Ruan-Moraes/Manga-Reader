import unittest

import numpy as np

from paired_marks import CORPUS, components, coverage, evidence, pairs, read, reference, similar


class PairedMarksTest(unittest.TestCase):
    def setUp(self):
        self.image = np.full((100, 140), 255, np.uint8)
        self.image[10:20, 10:30] = 0
        self.image[25:30, 15:25] = 0
        self.points = [(11, 11), (16, 26)]
        self.refs = reference(self.image, self.points)

    def find(self):
        labels, stats = components(self.image)
        matches = [similar(labels, stats, ref) for ref in self.refs]
        return list(pairs(stats, self.refs, matches))

    def test_translation_and_uniform_scale_keep_the_pair(self):
        self.image[10:30, 70:110] = 0
        self.image[40:50, 80:100] = 0
        self.assertEqual(len(self.find()), 2)

    def test_isolated_or_reversed_marks_do_not_make_another_pair(self):
        self.image[35:45, 85:105] = 0
        self.image[15:20, 90:100] = 0
        self.assertEqual(len(self.find()), 1)

    def test_wrong_relative_scale_rejects_the_second_pair(self):
        self.image[10:20, 80:100] = 0
        self.image[23:33, 80:100] = 0
        self.assertEqual(len(self.find()), 1)

    def test_two_points_must_select_distinct_ink_components(self):
        for other in [(12, 12), (40, 40), (-1, 0), (150, 0)]:
            with self.assertRaises(ValueError):
                reference(self.image, [self.points[0], other])

    def test_diagonal_contact_connects_both_strokes(self):
        self.image[20:25, 30:35] = 0
        with self.assertRaises(ValueError):
            reference(self.image, [(10, 10), (32, 23)])

    def test_coverage_counts_ink_not_rectangle_area(self):
        mask = np.zeros((10, 10), bool)
        mask[2:5, 3] = True
        mask[4, 6] = True
        self.assertEqual(coverage(mask, [0, 0, .5, 1]), .75)
        self.assertEqual(coverage(mask, [.5, 0, 1, 1]), .25)

    def test_unassigned_marks_in_the_real_page_have_only_partial_detector_support(self):
        name = "ubunchu-ja-ch01/p06.png"
        image = read(CORPUS / name)
        points = [(840, 175), (843, 199)]
        first, second = evidence(name, image, points, image)
        self.assertEqual([first["ink"], second["ink"]], [117, 40])
        for item in (first, second):
            self.assertEqual(item["ocr"], {})
            self.assertEqual(item["unchanged_ink"], item["ink"])
            self.assertEqual(len(item["detector"]), 1)
            self.assertTrue(.5 < max(item["detector"].values()) < .6)
        with self.assertRaises(ValueError):
            evidence(name, image, points, image[:-1])
