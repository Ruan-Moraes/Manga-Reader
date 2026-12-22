"""Review frozen renders using final glyph geometry and independent image comparisons."""
import argparse
from collections import Counter
from html import escape
import json
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

from semantic_review import CORPUS, FIXTURES


def typography(lines):
    widths = [line["width"] for line in lines if line["width"] > 0]
    ratio = min(widths) / max(widths) if widths else 1
    hyphens = sum(line["hyphen"] for line in lines)
    consecutive = any(a["hyphen"] and b["hyphen"] for a, b in zip(lines, lines[1:]))
    return ratio, hyphens, consecutive


def long_strokes(gray):
    ink = (gray < 110).astype(np.uint8)
    horizontal = cv2.morphologyEx(ink, cv2.MORPH_OPEN, np.ones((1, 61), np.uint8), borderValue=0)
    vertical = cv2.morphologyEx(ink, cv2.MORPH_OPEN, np.ones((61, 1), np.uint8), borderValue=0)
    return (horizontal | vertical).astype(bool)


def ink_groups(old, inside, unchanged):
    """Classify surviving pixels by their original component, before clipping out new text."""
    if not unchanged.any():
        return np.zeros_like(old)
    count, labels = cv2.connectedComponents((old < 110).astype(np.uint8), connectivity=8)
    outside = np.zeros(count, dtype=bool)
    outside[labels[~inside]] = True
    for edge in (labels[0], labels[-1], labels[:, 0], labels[:, -1]):
        outside[edge] = True
    partial = np.zeros(count, dtype=bool)
    partial[labels[~unchanged]] = True
    groups = np.zeros_like(old)
    surviving = labels[unchanged]
    groups[unchanged] = np.where(outside[surviving], 1, np.where(partial[surviving], 2, 3))
    return groups


def intact_components(groups, left, top):
    """Locate complete components in page coordinates, largest first."""
    if not np.any(groups == 3):
        return []
    _, _, stats, _ = cv2.connectedComponentsWithStats((groups == 3).astype(np.uint8), connectivity=8)
    boxes = [dict(x=left+x, y=top+y, width=w, height=h, pixels=n)
             for x, y, w, h, n in stats[1:].tolist()]
    return sorted(boxes, key=lambda b: (-b["pixels"], b["y"], b["x"]))


def comparison(src, dst, rect):
    width = rect[2] - rect[0]
    pair = Image.new("RGB", (2*width+4, rect[3]-rect[1]), "#777777")
    pair.paste(src.crop(rect), (0, 0))
    pair.paste(dst.crop(rect), (width+4, 0))
    return pair


def detail_rect(box, size, pad=24):
    x, y = box["x"], box["y"]
    return (max(0, x-pad), max(0, y-pad), min(size[0], x+box["width"]+pad),
            min(size[1], y+box["height"]+pad))


def mixed_footer(old, new, bounds, font, text_bottom):
    """Return a proposed source crop (exclusive right/bottom) for offline rereading."""
    x, y, width, height = bounds
    edge = y + height
    top = max(0, edge-font, int(np.ceil(text_bottom))+2)
    if top >= edge:
        return None
    roi = np.s_[top:edge+font+1, max(0, x-font):x+width+font+1]
    source, target = old[roi], new[roi]
    count, labels, stats, _ = cv2.connectedComponentsWithStats((source < 110).astype(np.uint8))
    kept = np.bincount(labels[cv2.absdiff(source, target) <= 8], minlength=count)
    erased = np.bincount(labels[target > 200], minlength=count)
    marks = []
    for i, (u, v, w, h, area) in enumerate(stats[1:].tolist(), 1):
        left = max(0, x-font) + u
        center = top + v + h/2
        if (v == 0 or v+h == source.shape[0] or left < x or left+w > x+width
                or abs(center-edge) > font/2 or not font/4 <= h <= font
                or not font/5 <= w <= font or area < 10):
            continue
        if kept[i] >= .8*area or erased[i] >= .8*area:
            marks.append((left, left+w, center, kept[i] >= .8*area, top+v, top+v+h))
    # Keep scanning after the alert fires so the crop includes the tail of the row.
    marks.sort()
    best = None
    for _, _, baseline, *_ in marks:
        end, saved, removed = -1, 0, 0
        for left, right, center, survives, upper, lower in marks:
            if abs(center-baseline) > font/3:
                continue
            if not (saved or removed) or left-end > font/2:
                saved = removed = 0
                start, end, first, last = left, right, upper, lower
            end, first, last = max(end, right), min(first, upper), max(last, lower)
            saved += int(survives)
            removed += int(not survives)
            if saved >= 2 and removed:
                candidate = (saved+removed, end-start, start, first, end, last)
                if best is None or candidate[:2] > best[:2]:
                    best = candidate
    if best is None:
        return None
    _, _, left, upper, right, lower = best
    # Leave the split line at the first stroke to avoid taking the previous line's punctuation.
    return max(0, left-2), upper, min(old.shape[1], right+2), min(old.shape[0], lower+1)


def inspect(before, after, strokes, polygon, lines, font, *, details=False):
    h, w = before.shape
    points = np.rint(np.array(polygon) * [w, h]).astype(np.int32)
    x, y, width, height = cv2.boundingRect(points)
    pad = max(12, font)
    left, top = max(0, x-pad), max(0, y-pad)
    right, bottom = min(w, x+width+pad), min(h, y+height+pad)
    roi = np.s_[top:bottom, left:right]
    old, new = before[roi], after[roi]
    inside = cv2.fillConvexPoly(np.zeros_like(old), points - np.array([left, top], dtype=np.int32), 1).astype(bool)
    # Tolerance for differences between Java and Pillow JPEG decoding.
    unchanged = (old < 110) & (cv2.absdiff(old, new) <= 8) & inside & ~strokes[roi]
    for line in lines:
        x0, y0 = line["x"] - left, line["y"] - top
        x1, y1 = x0 + line["width"], y0 + line["height"]
        unchanged[max(0, int(y0)-2):max(0, int(y1)+3), max(0, int(x0)-2):max(0, int(x1)+3)] = False
    # Look for broken frame lines even outside the OCR polygon.
    lost = int((strokes[roi] & (new > 200)).sum())
    result = int(unchanged.sum()), lost
    if details:
        return (*result, ink_groups(old, inside, unchanged), left, top)
    return result


def crop_rect(polygon, lines, size, pad):
    w, h = size
    xs = [p[0] * w for p in polygon]
    ys = [p[1] * h for p in polygon]
    for line in lines:
        xs.extend((line["x"], line["x"] + line["width"]))
        ys.extend((line["y"], line["y"] + line["height"]))
    return (max(0, int(min(xs))-pad), max(0, int(min(ys))-pad),
            min(w, int(max(xs))+pad+1), min(h, int(max(ys))+pad+1))


def audit(folder, output):
    output.mkdir(parents=True, exist_ok=True)
    rows = []
    fixtures = sorted(FIXTURES.glob("*.json"))
    if not fixtures:
        raise ValueError("Corpus vazio")
    for path in fixtures:
        page = json.loads(path.read_text(encoding="utf-8"))
        metrics = json.loads((folder / (path.name + ".metrics.json")).read_text())
        records = json.loads((folder / (path.name + ".audit.json")).read_text())
        if (metrics["page"] != page["page"] or len(records) != metrics["total"]
                or sum(r["text"] for r in records) != metrics["text"]
                or [r["index"] for r in records if r["text"] and not r["font"]] != metrics["missingIndices"]):
            raise ValueError(path.name)
        with Image.open(CORPUS / page["page"]) as src, Image.open(folder / metrics["file"]) as dst:
            if src.size != dst.size or src.size != (page["width"], page["height"]):
                raise ValueError(path.name)
            before, after = np.asarray(src.convert("L")), np.asarray(dst.convert("L"))
            strokes = long_strokes(before)
            for i, (region, record) in enumerate(zip(page["regions"], records, strict=True)):
                lines, font = record["lines"], record["font"]
                if record["index"] != i or bool(font) != bool(lines):
                    raise ValueError(f"{path.name} #{i}")
                if not record["text"] or not font:
                    continue
                ratio, hyphens, consecutive = typography(lines)
                residual, lost, groups, left, top = inspect(
                    before, after, strokes, region["polygon"], lines, font, details=True)
                crossing, partial, intact = np.bincount(groups.ravel(), minlength=4)[1:].tolist()
                flags = []
                bounds = cv2.boundingRect(np.rint(np.array(region["polygon"]) * src.size).astype(np.int32))
                footer = mixed_footer(before, after, bounds, font, max(line["y"]+line["height"] for line in lines))
                if footer:
                    flags.append("rodapé parcialmente apagado")
                if ratio < .30:
                    flags.append("linha curta")
                if hyphens >= 2 or consecutive:
                    flags.append("hifenização")
                if residual >= 40:
                    flags.append("tinta")
                if lost >= 8:
                    flags.append("traço")
                key = f"{path.stem}-{i}"
                rect = crop_rect(region["polygon"], lines, src.size, max(20, font))
                comparison(src, dst, rect).save(output / (key + ".png"))
                components = intact_components(groups, left, top)
                if "tinta" in flags:
                    marked = np.array(dst.crop(rect).convert("RGB"))
                    ys, xs = np.nonzero(groups)
                    colors = np.array([[0, 0, 0], [0, 145, 230], [255, 143, 0], [225, 0, 115]], dtype=np.uint8)
                    marked[ys + top - rect[1], xs + left - rect[0]] = colors[groups[ys, xs]]
                    Image.fromarray(marked).save(output / (key + ".ink.png"))
                    if components:
                        detail = comparison(src, dst, detail_rect(components[0], src.size))
                        detail.resize((detail.width*4, detail.height*4), Image.Resampling.NEAREST).save(
                            output / (key + ".detail.png"))
                if footer:
                    src.crop(footer).save(output / (key + ".footer.png"))
                rows.append(dict(footer=footer, components=components, crossing=crossing, partial=partial, intact=intact, key=key, font=font, ratio=round(ratio, 4), hyphens=hyphens,
                                 consecutive=consecutive, residual=residual, lost=lost, flags=flags))
    counts = Counter(flag for row in rows for flag in row["flags"])
    ink_rows = [row for row in rows if "tinta" in row["flags"]]
    filters = {"intact": "Tinta com componente inteiro", "partial": "Tinta com componente parcial",
               "crossing": "Tinta ligada ao exterior"}
    ink_counts = {k: sum(row[k] > 0 for row in ink_rows) for k in filters}
    summary = dict(ink_counts=ink_counts, pages=len(fixtures), drawn=len(rows), flagged=sum(bool(r["flags"]) for r in rows),
                   counts=counts, inserted=sum(r["hyphens"] for r in rows))
    rows.sort(key=lambda r: (-len(r["flags"]), -r["lost"], -r["residual"], r["ratio"]))
    (output / "audit.json").write_text(json.dumps(dict(summary=summary, rows=rows), indent=2, ensure_ascii=False))
    html = ['<!doctype html><html lang="pt-BR"><meta charset="utf-8"><title>Revisão visual</title>',
            '<style>body{font:16px system-ui;margin:2em;background:#eef2f3}article{padding:1em;background:white;margin:1em 0}img{display:block;max-width:100%;margin-top:1em}</style>',
            '<h1>Revisão visual do corpus</h1>',
            f'<p>{len(rows)} regiões desenhadas · {summary["flagged"]} para conferir · original à esquerda</p>',
            '<p>Os alertas indicam candidatos para inspeção. A tinta pode pertencer ao desenho.</p>',
            '<select onchange="document.querySelectorAll(\'article\').forEach(a=>a.hidden=!a.dataset.flags.includes(this.value))">',
            '<option value="">Todas as regiões</option>', *[f'<option value="{f}">{f} ({n})</option>' for f, n in counts.items()],
            *[f'<option value="{k}">{label} ({ink_counts[k]})</option>' for k, label in filters.items()], '</select>']
    for row in rows:
        key, flags = escape(row["key"]), ", ".join(row["flags"])
        tags, overlay = flags, ""
        if "tinta" in row["flags"]:
            tags += " " + " ".join(k for k in filters if row[k])
            overlay = (f'<details><summary>Ver tinta sinalizada</summary>'
                       f'Rosa · inteiro ({row["intact"]} px) · Laranja · parcial ({row["partial"]} px) · '
                       f'Azul · ligado ao exterior ({row["crossing"]} px)'
                       f'<img loading="lazy" alt="Tinta por componente" src="{key}.ink.png"></details>')
            if row["components"]:
                box = row["components"][0]
                overlay += (f'<details><summary>Ampliar o maior de {len(row["components"])} '
                            f'componentes inteiros · {box["pixels"]} px</summary>'
                            f'Posição ({box["x"]}, {box["y"]}) · {box["width"]} × {box["height"]} px'
                            f'<img loading="lazy" alt="Detalhe original e traduzido" src="{key}.detail.png"></details>')
        if row["footer"]:
            overlay += (f'<details><summary>Recorte original para releitura · {row["footer"]}</summary>'
                        f'<img loading="lazy" alt="Inscrição candidata" src="{key}.footer.png"></details>')
        html.append(f'<article data-flags="{tags}"><b>{key}</b> · {flags} <br>'
                    f'{row["font"]} px · proporção {row["ratio"]:.2f} · hífens {row["hyphens"]} · '
                    f'tinta mantida {row["residual"]} px · traço clareado {row["lost"]} px'
                    f'<img loading="lazy" alt="Original e tradução" src="{key}.png">{overlay}</article>')
    (output / "index.html").write_text("\n".join(html) + "</html>", encoding="utf-8")
    return summary


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    print(audit(args.folder, args.output))
