"""Offline evaluation of Manga Image Translator's 48px recognizer on fixed line crops."""
import argparse
import hashlib
import json
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

from evaluate_footer import controls, handwriting_controls, normalize, white_margin
from footer_ocr import variants


def checked(path, digest):
    with path.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != digest:
            raise ValueError(f"SHA-256 inválido para {path.name}")
    return path


def decode(indices, alphabet):
    parts = []
    for index in indices:
        token = alphabet[int(index)]
        if token == "</S>":
            break
        if token != "<S>":
            parts.append(" " if token == "<SP>" else token)
    return "".join(parts)


def local_reader(directory):
    weights = checked(directory / "ocr_ar_48px.ckpt",
                      "29daa46d080818bb4ab239a518a88338cbccff8f901bef8c9db191a7cb97671d")
    dictionary = checked(directory / "alphabet-all-v7.txt",
                         "f5722368146aa0fbcc9f4726866e4efc3203318ebb66c811d8cbbe915576538a")
    import torch
    from manga_translator.ocr.model_48px import OCR

    alphabet = dictionary.read_text(encoding="utf-8").splitlines()
    model = OCR(alphabet, 768)
    model.load_state_dict(torch.load(weights, map_location="cpu", weights_only=True))
    model.eval()

    @torch.inference_mode()
    def read(gray):
        width = max(1, round(gray.shape[1]*48/gray.shape[0]))
        line = cv2.resize(gray, (width, 48), interpolation=cv2.INTER_LINEAR)
        pixels = np.zeros((1, 3, 48, width+7), dtype=np.uint8)
        pixels[:, :, :, :width] = line
        tensor = (torch.from_numpy(pixels).float()-127.5)/127.5
        result = model.infer_beam_batch_tensor(tensor, [width], beams_k=5, max_seq_length=255)
        return decode(result[0][0], alphabet)

    return read


def evaluate(read, samples):
    rows = []
    counts = dict(correct=0, wrong=0, skipped=0)
    for key, expected, gray in samples:
        text = read(gray)
        normalized = normalize(text)
        outcome = "skipped" if not normalized else "correct" if normalized == normalize(expected) else "wrong"
        counts[outcome] += 1
        rows.append(dict(key=key, expected=expected, text=text, outcome=outcome))
    return dict(counts=counts, rows=rows)


def agreement(rows, easy_rows):
    """Only compare raw readings for the same controls, regardless of report order."""
    reference = {row["key"]: row for row in easy_rows}
    if len(reference) != len(easy_rows) or set(reference) != {row["key"] for row in rows} or len(rows) != len(reference):
        raise ValueError("Controles diferentes ou duplicados")
    counts = dict(correct=0, wrong=0, skipped=0)
    for row in rows:
        other = reference[row["key"]]
        if row["expected"] != other["expected"]:
            raise ValueError("Transcrições de referência diferentes")
        text = normalize(row["text"])
        if not text or text != normalize(other["proposed"]["raw"]):
            counts["skipped"] += 1
        else:
            counts["correct" if text == normalize(row["expected"]) else "wrong"] += 1
    return counts


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("models", type=Path)
    parser.add_argument("--probe", type=Path)
    parser.add_argument("--easy-report", type=Path)
    parser.add_argument("--handwriting", action="store_true")
    parser.add_argument("--compare-padding", action="store_true")
    args = parser.parse_args()
    read = local_reader(args.models)
    samples = list(handwriting_controls() if args.handwriting else controls())
    report = evaluate(read, samples)
    if args.compare_padding:
        padded = ((key, label, white_margin(gray))
                  for key, label, gray in samples)
        report["padded"] = evaluate(read, padded)
    if args.easy_report:
        easy = json.loads(args.easy_report.read_text(encoding="utf-8"))
        report["agreement"] = agreement(report["rows"], easy["rows"])
    if args.probe:
        with Image.open(args.probe) as image:
            report["probe"] = {name: read(gray) for name, gray in variants(np.asarray(image.convert("L")))}
    print(json.dumps(report, ensure_ascii=False, indent=2))
