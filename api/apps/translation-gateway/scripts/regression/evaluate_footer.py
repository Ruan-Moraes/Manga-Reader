"""Compare offline Japanese rereadings with separately transcribed single-line controls."""
import argparse
from collections import Counter
import json
from pathlib import Path
import unicodedata

import numpy as np
from PIL import Image

from footer_ocr import local_reader, review
from semantic_review import CORPUS, FIXTURES


def normalize(text):
    return "".join(unicodedata.normalize("NFKC", text).split())


def candidates(readings):
    """Compare fixed policies. Missing readings count as abstentions, never votes."""
    texts = {r["variant"]: normalize(r["text"]) for r in readings}
    raw = texts.get("raw", "")
    votes = Counter(texts.values())
    return {
        "raw": raw,
        "highest": normalize(max(readings, key=lambda r: r["score"])["text"]) if readings else "",
        "three": next((text for text, n in votes.items() if text and n >= 3), ""),
        "unanimous": raw if votes[raw] == 4 else "",
    }


def controls():
    manifest = json.loads(Path(__file__).with_name("footer_controls.json").read_text(encoding="utf-8"))
    for key, samples in manifest.items():
        fixture = json.loads((FIXTURES / (key + ".json")).read_text(encoding="utf-8"))
        with Image.open(CORPUS / fixture["page"]) as page:
            for index, expected in samples.items():
                x, y = zip(*fixture["regions"][int(index)]["polygon"])
                rect = (round(min(x)*page.width), round(min(y)*page.height),
                        round(max(x)*page.width), round(max(y)*page.height))
                yield f"{key}-{index}", expected, np.asarray(page.crop(rect).convert("L"))


def white_margin(gray):
    return np.pad(gray, max(1, round(gray.shape[0]/5)), constant_values=255)


def line_crop(page, rect):
    left, top, right, bottom = rect
    if not (0 <= left < right <= page.width and 0 <= top < bottom <= page.height):
        raise ValueError(f"Recorte fora da página: {rect}")
    return np.asarray(page.crop(rect).convert("L"))


def handwriting_controls():
    manifest = json.loads(Path(__file__).with_name("handwriting_controls.json").read_text(encoding="utf-8"))
    for key, samples in manifest.items():
        fixture = json.loads((FIXTURES / (key + ".json")).read_text(encoding="utf-8"))
        with Image.open(CORPUS / fixture["page"]) as page:
            for rect, expected in samples:
                yield f"{key}-line-{rect[0]}-{rect[1]}", expected, line_crop(page, rect)


def evaluate(reader, samples):
    rows = []
    counts = {name: dict(correct=0, wrong=0, skipped=0) for name in candidates([])}
    counts["padded"] = dict(correct=0, wrong=0, skipped=0)
    for key, expected, gray in samples:
        readings = review(reader, gray)["readings"]
        proposed = candidates(readings)
        # Separate exploratory control. It must not change the original four votes.
        extra = reader.recognize(white_margin(gray))
        proposed["padded"] = normalize(extra[0][1]) if extra else ""
        for name, text in proposed.items():
            outcome = "skipped" if not text else "correct" if text == normalize(expected) else "wrong"
            counts[name][outcome] += 1
        rows.append(dict(key=key, expected=expected, readings=readings, proposed=proposed))
    return dict(counts=counts, rows=rows)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("models", type=Path)
    parser.add_argument("--handwriting", action="store_true")
    args = parser.parse_args()
    samples = handwriting_controls() if args.handwriting else controls()
    print(json.dumps(evaluate(local_reader(args.models), samples), ensure_ascii=False, indent=2))
