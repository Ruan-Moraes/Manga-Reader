"""Offline Japanese rereading experiment. Never write translations or modify the gallery."""
import argparse
import hashlib
import json
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

MODEL = "japanese_g2.pth"
SHA256 = "afbb32b0485297de5a7c1f59aeecac12c69f32b15cedd3c3d8c2e8529de85af3"


def variants(gray):
    """Keep the raw reading and compare several stroke widths on a separate copy."""
    height, width = gray.shape
    _, labels, stats, _ = cv2.connectedComponentsWithStats((gray < 110).astype(np.uint8))
    keep = np.zeros(len(stats), np.uint8)
    for i, (x, y, w, h, _) in enumerate(stats[1:], 1):
        corner = y+h == height and (x == 0 or x+w == width)
        if not corner:
            keep[i] = 1
    if not keep.any():
        return
    yield "raw", gray
    mask = cv2.dilate(keep[labels], np.ones((3, 3), np.uint8))
    isolated = np.where(mask, gray, 255)
    padded = np.pad(isolated, max(1, round(height/5)), constant_values=255)
    enlarged = cv2.resize(padded, None, fx=3, fy=3, interpolation=cv2.INTER_CUBIC)
    for radius in (0, 1, 2):
        size = 2*radius + 1
        yield f"thin-{radius}", cv2.dilate(enlarged, np.ones((size, size), np.uint8))


def review(reader, gray):
    readings = []
    for name, image in variants(gray):
        result = reader.recognize(image)
        text, score = result[0][1:] if result else ("", 0)
        readings.append(dict(variant=name, text=text, score=round(float(score), 4)))
    return dict(readings=readings, disagreement=len({r["text"] for r in readings}) > 1)


def local_reader(directory):
    if hashlib.sha256((directory / MODEL).read_bytes()).hexdigest() != SHA256:
        raise ValueError("Modelo japonês diferente do avaliado")
    import easyocr
    return easyocr.Reader(["ja"], gpu=False, detector=False, download_enabled=False,
                          model_storage_directory=str(directory.resolve()), quantize=False)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("models", type=Path)
    parser.add_argument("crops", nargs="+", type=Path)
    args = parser.parse_args()
    reader = local_reader(args.models)
    for crop in args.crops:
        with Image.open(crop) as source:
            report = review(reader, np.asarray(source.convert("L")))
        print(json.dumps(dict(file=crop.name, **report), ensure_ascii=False))
