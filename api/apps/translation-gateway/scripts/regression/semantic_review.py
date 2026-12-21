"""Local semantic mask and LaMa previews for frozen, versioned comic pages."""
import argparse
import hashlib
from html import escape
import json
from pathlib import Path
from time import perf_counter

import cv2
import numpy as np
from PIL import Image, ImageDraw

MODULE = Path(__file__).resolve().parents[2]
FIXTURES = MODULE / "src/test/resources/visual-regression/corpus"
CORPUS = MODULE.parents[2] / "web/apps/gateway-tester/corpus"
TEXT_SHA = "1a86ace74961413cbd650002e7bb4dcec4980ffa21b2f19b86933372071d718f"
LAMA_SHA = "1faef5301d78db7dda502fe59966957ec4b79dd64e16f03ed96913c7a4eb68d6"
TEXT_SIZE, PATCH_SIZE = 1024, 512
# A 50 px opening protected vertical kana as borders on scans. Keep longer uninterrupted runs.
FRAME_RUN = 80
# Require a confident seed and a majority of the connected component inside the OCR region.
SEED, EDGE, MIN_SHARE = .5, .35, .55
MAX_GROWTH = 10


def verify_weights(path, expected):
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    if digest.hexdigest() != expected:
        raise ValueError(f"Unexpected SHA-256 for {path.name}")


def dilate(mask, radius):
    kernel = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (radius * 2 + 1,) * 2)
    return cv2.dilate(mask.astype(np.uint8), kernel).astype(bool)


def protected_pixels(ink, other):
    protected = dilate(other, 1)
    for shape in [(1, FRAME_RUN), (FRAME_RUN, 1)]:
        protected |= cv2.morphologyEx(ink, cv2.MORPH_OPEN, np.ones(shape, np.uint8)).astype(bool)
    return protected


def build_mask(image, score, target, other, fringe):
    if score.shape != target.shape or not np.isfinite(score).all():
        raise ValueError("Invalid segmentation output")
    ink = (cv2.cvtColor(image, cv2.COLOR_RGB2GRAY) < 120).astype(np.uint8)
    protected = protected_pixels(ink, other)

    # Split on protected lines before measuring component ownership.
    active = (score > EDGE) & ~protected
    _, labels, stats, _ = cv2.connectedComponentsWithStats(active.astype(np.uint8))
    votes = np.bincount(labels[target & active & (score > SEED)], minlength=len(stats))
    selected = votes > MIN_SHARE * stats[:, cv2.CC_STAT_AREA]
    selected[0] = False
    allowed = dilate(target, MAX_GROWTH) & ~protected
    mask = selected[labels] & allowed
    # Keep unrelated dark strokes, e.g. hair inside a concave group of text lines.
    # The segmenter can miss stroke ends touching a frame. Complete a connected
    # stroke only when a majority of it belongs to this text, after removing borders.
    _, strokes, sizes, _ = cv2.connectedComponentsWithStats((ink & ~protected).astype(np.uint8))
    covered = np.bincount(strokes[mask], minlength=len(sizes))
    owned = covered > MIN_SHARE * sizes[:, cv2.CC_STAT_AREA]
    owned[0] = False
    mask |= owned[strokes] & allowed
    allowed &= ~ink.astype(bool) | mask
    for _ in range(fringe):
        mask = dilate(mask, 1) & allowed
    return mask


def composite(image, patch, mask):
    if image.shape != patch.shape or image.shape[:2] != mask.shape:
        raise ValueError("Incompatible patch geometry")
    result = image.copy()
    result[mask] = patch[mask]
    return result


def session(path):
    import onnxruntime as ort
    options = ort.SessionOptions()
    options.intra_op_num_threads = 4
    options.inter_op_num_threads = 1
    return ort.InferenceSession(str(path), options, providers=["CPUExecutionProvider"])


def tensor(image, size):
    resized = Image.fromarray(image).resize((size, size))
    return np.asarray(resized, dtype=np.float32).transpose(2, 0, 1)[None] / 255


def segment(model, image):
    prediction = model.run(["seg"], {"images": tensor(image, TEXT_SIZE)})[0]
    score = Image.fromarray(prediction[0, 0]).resize(image.shape[1::-1])
    return np.asarray(score)


def restore(model, image, mask):
    if not mask.any():
        return image.copy()
    down = Image.fromarray(mask.astype(np.uint8) * 255).resize((PATCH_SIZE, PATCH_SIZE))
    inputs = {"image": tensor(image, PATCH_SIZE), "mask": (np.asarray(down) > 100).astype(np.float32)[None, None]}
    prediction = model.run(["output"], inputs)[0][0].transpose(1, 2, 0)
    if not np.isfinite(prediction).all():
        raise ValueError("Invalid LaMa output")
    patch = Image.fromarray(np.rint(prediction.clip(0, 255)).astype(np.uint8)).resize(image.shape[1::-1])
    return composite(image, np.asarray(patch), mask)


def window(name, index):
    if name not in {path.stem for path in FIXTURES.glob("*.json")}:
        raise ValueError("Expected a versioned corpus fixture")
    fixture = json.loads((FIXTURES / f"{name}.json").read_text())
    if not 0 <= index < len(fixture["regions"]):
        raise ValueError("Invalid region index")
    source = (CORPUS / fixture["page"]).resolve()
    if not source.is_relative_to(CORPUS.resolve()):
        raise ValueError("Page outside corpus")
    with Image.open(source) as page:
        w, h = page.size
        polygons = [[(x*w, y*h) for x, y in region["polygon"]] for region in fixture["regions"]]
        xs, ys = zip(*polygons[index])
        extent = max(max(xs) - min(xs), max(ys) - min(ys))
        side = min(w, h, max(PATCH_SIZE, round(extent * 1.55)))
        if extent > side:
            raise ValueError("Region too large for one square window")
        left = max(0, min(w - side, round((min(xs) + max(xs) - side) / 2)))
        top = max(0, min(h - side, round((min(ys) + max(ys) - side) / 2)))
        image = page.crop((left, top, left + side, top + side)).convert("RGB")
    target = Image.new("L", image.size)
    other = Image.new("L", image.size)
    for i, polygon in enumerate(polygons):
        ImageDraw.Draw(target if i == index else other).polygon([(x-left, y-top) for x, y in polygon], fill=255)
    margin = 20
    crop = (max(0, int(min(xs)-left)-margin), max(0, int(min(ys)-top)-margin),
            min(side, int(max(xs)-left)+margin), min(side, int(max(ys)-top)+margin))
    return np.asarray(image), np.asarray(target) > 0, np.asarray(other) > 0, crop, (left + crop[0], top + crop[1])


def mask_risk(image, mask):
    if not mask.any():
        return "empty"
    if np.mean(np.ptp(image[mask], axis=1) > 45) > .25:
        return "colour"
    _, _, stats, _ = cv2.connectedComponentsWithStats(mask.astype(np.uint8))
    if np.count_nonzero(stats[1:, cv2.CC_STAT_AREA] >= .1 * mask.sum()) > 1:
        return "multiple"
    _, _, w, h = cv2.boundingRect(mask.astype(np.uint8))
    if max(w, h) > PATCH_SIZE / 2 and max(w, h) > 5 * min(w, h):
        return "strip"
    return None


def reconstruction_risk(image, result, mask, protected):
    changed = np.any(result != image, axis=2)
    if (changed & (~mask | protected)).any():
        return "outside"
    if not changed.any():
        return "unchanged"
    # High-frequency structure in the new background can be lettering or invented strokes.
    edges = cv2.Canny(cv2.cvtColor(result, cv2.COLOR_RGB2GRAY), 60, 150)
    if np.mean(edges[mask] > 0) > .15:
        return "texture"
    return None


def review(models, name, index, destination, fringe, baseline=None):
    image, target, other, crop, origin = window(name, index)
    ink = (cv2.cvtColor(image, cv2.COLOR_RGB2GRAY) < 120).astype(np.uint8)
    protected = protected_pixels(ink, other)
    start = perf_counter()
    decision = "review"
    if baseline is not None:
        page = json.loads((baseline / f"{name}.json.metrics.json").read_text())
        if page["file"] != f"{name}.png" or len(page["missingIndices"]) != page["missing"]:
            raise ValueError("Invalid baseline")
        if index not in page["missingIndices"]:
            decision = "baseline"
    mask = np.zeros_like(target)
    result = image
    if decision == "review":
        mask = build_mask(image, segment(models[0], image), target, other, fringe)
        risk = mask_risk(image, mask) if baseline is not None else None
        if not risk:
            candidate = restore(models[1], image, mask)
            if baseline is not None:
                risk = reconstruction_risk(image, candidate, mask, protected)
            if not risk:
                result = candidate
        decision = risk or "review"
    elapsed = perf_counter() - start
    changed = np.any(result != image, axis=2)
    if (changed & (~mask | protected)).any():
        raise ValueError("Unexpected change outside selected text")
    overlay = image.copy()
    overlay[mask] = (225, 49, 69)
    prefix = f"{name}-{index}"
    outputs = {"original": image, "overlay": overlay, "mask": mask.astype(np.uint8)*255,
               "protected": protected.astype(np.uint8)*255, "background": result}
    for label, pixels in outputs.items():
        Image.fromarray(pixels).crop(crop).save(destination / f"{prefix}-{label}.png")
    return dict(prefix=prefix, decision=decision, fixture=name, region=index, x=origin[0], y=origin[1], seconds=round(elapsed, 3), masked=int(mask.sum()),
                changed=int(changed.sum()), overlap=int((other & changed).sum()), fringe=fringe)


def gallery(destination, rows):
    html = ['''<!doctype html><html lang="pt-BR"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>Toonlira · Revisão de fundos</title><style>
body{background:#f4f3ef;color:#143639;font:16px/1.5 system-ui;max-width:1200px;padding:2vw;margin:auto}
article{background:white;border-radius:14px;padding:18px;margin:16px 0;break-inside:avoid}
div{display:flex;gap:12px;flex-wrap:wrap}figure{flex:1;min-width:min(100%,245px);margin:0}
img{width:100%}h2{font-size:1em;overflow-wrap:anywhere}a{color:inherit}small{color:#566}
</style><h1>Revisão de fundos</h1><p>Experimento local. O vermelho marca a área de reconstrução. Confira contornos, resíduos e molduras antes de aprovar cada fundo. As provas de composição usam as traduções gravadas e precisam de revisão.</p>''']
    for row in rows:
        prefix = escape(row["prefix"])
        html.append(f'<article><h2>{prefix}</h2><div>')
        labels = {"review": "Prévia para revisão", "baseline": "Manter render atual", "colour": "Arte colorida",
                  "multiple": "Blocos separados", "strip": "Faixa longa", "empty": "Sem evidência",
                  "outside": "Área protegida", "texture": "Textura instável", "unchanged": "Sem alteração"}
        decision = row.get("decision", "review")
        html.append(f'<p>{labels[decision]}</p>')
        panels = [("original", "Original"), ("overlay", "Máscara")]
        if decision == "review":
            panels.append(("background", "Prévia LaMa"))
        if (destination / f"{prefix}-typeset.png").is_file():
            panels.append(("typeset", "Prova de composição"))
        for key, title in panels:
            file = f"{prefix}-{key}.png"
            html.append(f'<figure><figcaption>{title}</figcaption><a href="{file}"><img src="{file}" alt="{title}"></a></figure>')
        html.append(f'</div><small>{row["masked"]} pixels na máscara · {row["overlap"]} alterações em regiões vizinhas · {row["seconds"]} s · <a href="{prefix}-mask.png">Máscara binária</a></small></article>')
    html.append('<footer>Uso local · Ubunchu! — Hiroshi Seo · Pepper&amp;Carrot — David Revoy e comunidade. Consulte o corpus para créditos e licenças.</footer></html>')
    (destination / "index.html").write_text("".join(html), encoding="utf-8")
    (destination / "metrics.json").write_text(json.dumps(rows, indent=2), encoding="utf-8")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("models", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("regions", nargs="+", help="fixture:index (zero-based)")
    parser.add_argument("--baseline", type=Path, help="DUMP_VISUAL directory for guarded hybrid review")
    parser.add_argument("--fringe", type=int, choices=range(MAX_GROWTH+1), default=7)
    args = parser.parse_args()
    text, lama = args.models / "text.onnx", args.models / "lama.onnx"
    verify_weights(text, TEXT_SHA)
    verify_weights(lama, LAMA_SHA)
    args.output.mkdir(parents=True, exist_ok=False)
    models = session(text), session(lama)
    rows = []
    for spec in args.regions:
        name, index = spec.rsplit(":", 1)
        rows.append(review(models, name, int(index), args.output, args.fringe, args.baseline))
    gallery(args.output, rows)


if __name__ == "__main__":
    main()
