"""Evaluate contour isolation and line straightening separately on the two existing OCR control sets."""
import argparse
import json
from pathlib import Path

from evaluate_48px import local_reader as model48
from evaluate_footer import controls, handwriting_controls, normalize
from footer_ocr import local_reader as easyocr
from line_geometry import straighten
from line_contours import isolate_and_straighten, without_contours


def compare(read, samples, transform=straighten):
    rows = []
    before = after = 0
    for key, label, gray in samples:
        corrected, kind = transform(gray)
        raw = read(gray)
        candidate = raw if kind == "unchanged" else read(corrected)
        before += normalize(raw) == normalize(label)
        after += normalize(candidate) == normalize(label)
        rows.append(dict(key=key, expected=label, kind=kind, raw=raw, corrected=candidate))
    return dict(total=len(rows), correct_before=before, correct_after=after, rows=rows)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("engine", choices=("48px", "easyocr"))
    parser.add_argument("models", type=Path)
    modes = {"straighten": straighten, "contours": without_contours, "both": isolate_and_straighten}
    parser.add_argument("--mode", choices=modes, default="straighten")
    args = parser.parse_args()
    transform = modes[args.mode]
    if args.engine == "48px":
        read = model48(args.models)
    else:
        reader = easyocr(args.models)

        def read(gray):
            result = reader.recognize(gray)
            return result[0][1] if result else ""

    print(json.dumps(dict(controls=compare(read, controls(), transform),
                          handwriting=compare(read, handwriting_controls(), transform)), ensure_ascii=False, indent=2))
