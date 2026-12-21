"""Compare the frozen corpus with PNGs exported by RealPageRegressionTest."""
import json
import os
import sys
from html import escape
from pathlib import Path
from string import Template
from urllib.parse import quote

module = Path(__file__).resolve().parents[2]
fixtures = module / "src/test/resources/visual-regression/corpus"
corpus = module.parents[2] / "web/apps/gateway-tester/corpus"
destination = Path(sys.argv[1]).resolve()
pages = []
for fixture in sorted(fixtures.glob("*.json")):
    metrics = destination / (fixture.name + ".metrics.json")
    page = json.loads(metrics.read_text(encoding="utf-8"))
    for image in [destination / page["file"], corpus / page["page"]]:
        if not image.is_file():
            raise FileNotFoundError(image)
    pages.append(page)

if not pages:
    sys.exit("Nenhuma página encontrada")
(destination / "metrics.json").write_text(json.dumps(pages, indent=2), encoding="utf-8")
pages.sort(key=lambda p: (p["state"] == "OK", p["page"]))
total = len(pages)
review = sum(p["state"] == "NEEDS_REVIEW" for p in pages)
missing = sum(p["missing"] for p in pages)
small = sum(p["small"] for p in pages)
document = Template("""<!doctype html><html lang="pt-BR"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Toonlira · revisão visual</title>
<style>body{font:16px system-ui;margin:0;color:#152332;background:#f3f5f8}main,header{padding:1rem 3vw}h1{margin:0 0 .4rem;font-size:1.65rem}p{max-width:70ch;line-height:1.45}nav{display:flex;gap:.7rem;position:sticky;top:0;padding:.8rem 3vw;background:#172738;color:white;flex-wrap:wrap}select,button{font:inherit;border-radius:6px;border:0;padding:.45rem;max-width:100%}section{margin-bottom:2rem}h2{font-size:1rem;overflow-wrap:anywhere}article{display:grid;grid-template-columns:1fr 1fr;gap:1rem}img{width:100%;display:block;margin-top:.45rem}body.single article{display:block}body.single article a:first-child{display:none}a{color:inherit}b{color:#a23f10}small{color:#476077}</style>
<header><h1>Toonlira · revisão de $total páginas</h1><strong>$review páginas para revisar · $missing trechos ausentes · $small em corpo pequeno</strong><p>Renderização local com dados gravados e preenchimento de teste. Os avisos avaliam a composição. Uma página sem aviso ainda pode conter erros de idioma. Abra cada imagem para ampliá-la.</p><small>Pepper&amp;Carrot — David Revoy e comunidade, CC BY 4.0 · Ubunchu! — Hiroshi Seo, CC BY-NC-SA 4.0 · Fiction House — domínio público nos EUA. Uso local de avaliação.</small></header>
<nav><select aria-label="Filtrar páginas" onchange="document.querySelectorAll('section').forEach(s=>s.hidden=this.value!=='all'&&s.dataset.state!==this.value)"><option value="all">Todas as páginas ($total)</option><option value="NEEDS_REVIEW">Revisar ($review)</option><option value="OK">Sem alerta ($ok)</option></select><button onclick="document.body.classList.toggle('single');this.textContent=document.body.classList.contains('single')?'Comparar lado a lado':'Só tradução'">Só tradução</button></nav><main>""").substitute(total=total, review=review, missing=missing, small=small, ok=total - review)
for page in pages:
    source = os.path.relpath(corpus / page["page"], destination)
    document += f'<section data-state="{escape(page["state"])}"><h2>{escape(page["page"])} · {page["total"]} regiões</h2>'
    if page["state"] != "OK":
        document += f'<p><b>Revisar</b> · Texto ausente em {page["missing"]} · Texto pequeno em {page["small"]}</p>'
    document += "<article>"
    for path, label in [(source, "Original"), (page["file"], "Tradução local")]:
        url = quote(path)
        document += f'<a href="{url}">{label}<img loading="lazy" src="{url}" alt="{label}"></a>'
    document += "</article></section>"
(destination / "index.html").write_text(document + "</main></html>", encoding="utf-8")
