#!/usr/bin/env bash
# Install the public FP32 weights used by the local rendering workers.
set -euo pipefail
if (( $# > 1 )); then
  echo "usage: $0 [lama_fp32.onnx]" >&2
  exit 2
fi
root="$(cd "$(dirname "$0")/../../../../.." && pwd)"
dir="$root/.local/inpainting"
target="$dir/lama_fp32.onnx"
sha=1faef5301d78db7dda502fe59966957ec4b79dd64e16f03ed96913c7a4eb68d6
url=https://huggingface.co/Carve/LaMa-ONNX/resolve/c3c0c9e468934d62e79c329e35d82dd09ff8c444/lama_fp32.onnx

verify() {
  [[ "$(sha256sum < "$1")" == "$sha  -" ]]
}

mkdir -p "$dir"
if [[ -e "$target" || -L "$target" ]]; then
  if [[ ! -L "$target" && -f "$target" ]] && verify "$target"; then
    echo "LaMa already installed: $target"
    exit 0
  fi
  echo "Refusing to overwrite unverified model: $target" >&2
  exit 1
fi
tmp="$(mktemp "$dir/.lama.XXXXXXXX")"
trap 'rm -f -- "$tmp"' EXIT
if (( $# )); then
  cp -- "$1" "$tmp"
else
  curl --fail --silent --show-error --location --proto '=https' --output "$tmp" "$url"
fi
if ! verify "$tmp"; then
  echo "Unexpected LaMa SHA-256" >&2
  exit 1
fi
ln -- "$tmp" "$target"
echo "LaMa installed: $target"
