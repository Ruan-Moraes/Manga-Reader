"""Find visual analogues of two unassigned ink components without modifying any page."""
import argparse
import json
from pathlib import Path

import cv2
import numpy as np
from PIL import Image, ImageDraw

from semantic_review import CORPUS, FIXTURES, MODULE

REPLAY = MODULE / "src/test/resources/corpus-replay"
SIDE = 24


def components(image):
    _, labels, stats, _ = cv2.connectedComponentsWithStats((image < 128).astype(np.uint8), connectivity=8)
    return labels, stats


def shape(labels, stats, index):
    x, y, w, h, _ = stats[index]
    mask = labels[y:y+h, x:x+w] == index
    return cv2.resize(mask.astype(np.float32), (SIDE, SIDE), interpolation=cv2.INTER_AREA)


def reference(image, points):
    labels, stats = components(image)
    h, w = image.shape
    if any(not (0 <= x < w and 0 <= y < h) for x, y in points):
        raise ValueError("Ponto fora da página")
    ids = [int(labels[y, x]) for x, y in points]
    if 0 in ids or len(set(ids)) != 2:
        raise ValueError("Escolha dois componentes de tinta distintos")
    return [(stats[i].astype(int), shape(labels, stats, i)) for i in ids]


def similar(labels, stats, ref, minimum=.65):
    box, target = ref
    _, _, w, h, _ = box
    widths, heights = stats[:, 2], stats[:, 3]
    # Bound the search by scale and aspect before normalizing. No rotation or reflection.
    candidates = np.flatnonzero((widths >= w / 2) & (widths <= 2 * w)
                                & (heights >= h / 2) & (heights <= 2 * h)
                                & (widths * h >= .65 * heights * w)
                                & (widths * h <= 1.5 * heights * w))
    hits = []
    for i in candidates:
        if i == 0:
            continue
        sample = shape(labels, stats, i)
        dice = float(2 * np.minimum(target, sample).sum() / (target.sum() + sample.sum()))
        if dice >= minimum:
            hits.append((dice, int(i)))
    return sorted(hits, reverse=True)


def displacement(first, second):
    a, b = first[:4], second[:4]
    return (b[:2] - a[:2] + (b[2:] - a[2:]) / 2) / a[2:]


def pairs(stats, refs, matches):
    first, second = (item[0] for item in refs)
    delta = displacement(first, second)
    for score, i in matches[0]:
        for other, j in matches[1]:
            if i == j or np.max(np.abs(displacement(stats[i], stats[j]) - delta)) > .35:
                continue
            scale = stats[j, 2:4] / stats[i, 2:4] * first[2:4] / second[2:4]
            if np.all((scale >= .7) & (scale <= 1.3)):
                yield min(score, other), i, j


def read(path):
    with Image.open(path) as image:
        return np.asarray(image.convert("L"))


def coverage(mask, box):
    h, w = mask.shape
    left, top, right, bottom = np.rint(np.asarray(box) * [w, h, w, h]).astype(int)
    return round(float(mask[top:bottom, left:right].sum() / mask.sum()), 3)


def evidence(page, image, points, rendered):
    replay = REPLAY / page
    regions = json.loads(replay.with_suffix(".regions.json").read_text(encoding="utf-8"))
    detection = json.loads(replay.with_suffix(".detections.json").read_text(encoding="utf-8"))
    labels, stats = components(image)
    if rendered is not None and rendered.shape != image.shape:
        raise ValueError("O render precisa ter as dimensões do original")
    rows = []
    for x, y in points:
        i = labels[y, x]
        mask = labels == i
        row = {"box_xywh": stats[i, :4].tolist(), "ink": int(stats[i, 4]),
               "ocr": {k: share for k, r in enumerate(regions) if (share := coverage(mask, r["box"]))},
               "detector": {r["id"]: share for r in detection.get("texts", []) if (share := coverage(mask, r["box"]))}}
        if rendered is not None:
            row["unchanged_ink"] = int(np.count_nonzero(rendered[mask] == image[mask]))
        rows.append(row)
    return rows


def review(name, points, output, rendered=None, minimum=.65):
    if not .5 <= minimum <= 1:
        raise ValueError("Similaridade fora do intervalo [0.5, 1]")
    fixtures = sorted(FIXTURES.glob("*.json"))
    pages = [json.loads(f.read_text(encoding="utf-8"))["page"] for f in fixtures]
    if name not in pages:
        raise ValueError("Página ausente do corpus")
    image = read(CORPUS / name)
    refs = reference(image, points)
    report = {"page": name, "minimum_dice": minimum, "pages": len(pages), "points": points,
              "components": evidence(name, image, points, read(rendered) if rendered else None)}
    hits = [[], []]
    joint = []
    for page in pages:
        labels, stats = components(read(CORPUS / page))
        matches = [similar(labels, stats, ref, minimum) for ref in refs]
        for n, group in enumerate(matches):
            hits[n].extend((score, page, stats[i, :4].tolist()) for score, i in group)
        joint.extend((score, page, stats[i, :4].tolist(), stats[j, :4].tolist())
                     for score, i, j in pairs(stats, refs, matches))
    report["pairs"] = sorted(joint, reverse=True)
    report["matches"] = [sorted(group, reverse=True) for group in hits]
    output.mkdir(parents=True, exist_ok=True)
    (output / "matches.json").write_text(json.dumps(report, indent=2, ensure_ascii=False), encoding="utf-8")
    sheet = Image.new("RGB", (5 * 200, 4 * 144), "white")
    draw = ImageDraw.Draw(sheet)
    for n, group in enumerate(report["matches"]):
        for i, (score, page, (x, y, w, h)) in enumerate(group[:10]):
            left, top = x + w // 2 - 99, y + h // 2 - 58
            col, row = i % 5 * 200, (2 * n + i // 5) * 144
            with Image.open(CORPUS / page) as original:
                sheet.paste(original.crop((left, top, left + 198, top + 116)), (col, row))
            a, b = col + x - left, row + y - top
            draw.rectangle((a-2, b-2, a+w+1, b+h+1), outline="red")
            draw.text((col, row + 118), f"{n+1}.{i+1}  {score:.3f}  {x},{y}", fill="black")
    sheet.save(output / "matches.png")
    return report


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("page")
    parser.add_argument("points", type=int, nargs=4, metavar="PX")
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--rendered", type=Path)
    parser.add_argument("--minimum-dice", type=float, default=.65, help="Somente para a busca visual local")
    args = parser.parse_args()
    result = review(args.page, [args.points[:2], args.points[2:]], args.output, args.rendered, args.minimum_dice)
    print(result["pages"], [len(m) for m in result["matches"]], len(result["pairs"]))
    print(result["components"])
