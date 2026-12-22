"""Isolate thin edge components on a grayscale copy for OCR experiments."""
import cv2
import numpy as np

from line_geometry import straighten


def without_contours(gray):
    height, width = gray.shape
    if height < 12 or width < 1.5*height:
        return gray, "unchanged"
    _, labels, stats, _ = cv2.connectedComponentsWithStats((gray < 110).astype(np.uint8))
    remove = np.zeros(len(stats), bool)
    for i, (x, y, w, h, _) in enumerate(stats[1:], 1):
        if w < max(12, .4*height) or (y != 0 and y+h != height):
            continue
        if h > height/4 or w < 4*h:
            continue
        component = labels[y:y+h, x:x+w] == i
        # Reject branches and components joined to glyphs.
        if component.sum(axis=0).max() > max(3, height/10):
            continue
        if np.any(np.count_nonzero(np.diff(np.pad(component, ((1, 1), (0, 0))), axis=0), axis=0) > 2):
            continue
        remove[i] = True
    if not remove.any():
        return gray, "unchanged"
    mask = remove[labels]
    kernel = np.ones((3, 3), np.uint8)
    fringe = cv2.dilate(mask.astype(np.uint8), kernel).astype(bool)
    protected = cv2.dilate(((labels > 0) & ~mask).astype(np.uint8), kernel).astype(bool)
    return np.where(fringe & ~protected, 255, gray), "contour"


def isolate_and_straighten(gray):
    isolated, kind = without_contours(gray)
    corrected, shift = straighten(isolated)
    if kind == "unchanged":
        return corrected, shift
    return corrected, kind if shift == "unchanged" else f"{kind}+{shift}"
