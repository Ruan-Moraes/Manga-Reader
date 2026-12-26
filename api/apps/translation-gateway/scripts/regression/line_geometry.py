"""Experimental straightening of horizontal grayscale crops for offline OCR."""
import numpy as np


def straighten(gray):
    """Seek a compact ink projection, moving whole columns without resampling."""
    height, width = gray.shape
    if width < 1.5*height or height < 8:
        return gray, "unchanged"
    y, x = np.nonzero(gray < 110)
    if len(x) < width or np.ptp(x) < .7*width or np.ptp(y) < height/3:
        return gray, "unchanged"

    def score(rows):
        # Smooth the histogram to avoid rewarding a single thin border.
        profile = np.bincount(rows).astype(float)
        smooth = np.convolve(profile, np.ones(max(2, height//8)))
        return smooth @ smooth

    axis = np.linspace(-1, 1, width)
    baseline = best = score(y)
    result = None
    for bend in (0, -.15, .15, -.3, .3):
        for slope in (0, -.1, .1, -.2, .2, -.3, .3):
            if not slope and not bend:
                continue
            trend = height * (axis*slope + axis**2*bend)
            offsets = np.rint(trend.max()-trend).astype(int)
            value = score(y+offsets[x])
            if value > best:
                best = value
                result = offsets, "curve" if bend else "slope"
    if best < 1.1*baseline:
        return gray, "unchanged"
    offsets, kind = result
    output = np.full((height+offsets.max(), width), 255, dtype=gray.dtype)
    output[np.arange(height)[:, None]+offsets, np.arange(width)] = gray
    occupied = np.flatnonzero(np.any(output < 255, axis=1))
    return output[occupied[0]:occupied[-1]+1], kind
