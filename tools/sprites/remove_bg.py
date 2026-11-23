#!/usr/bin/env python3
"""Quita el fondo blanco opaco de un logo y lo guarda con alfa.

Marca como fondo solo los píxeles casi blancos conectados con el borde de la imagen, así los blancos
internos (ojos, papeles, brillos) se conservan. El borde del fondo se suaviza para evitar dientes de sierra.

Uso: python remove_bg.py ENTRADA.png SALIDA.png [--threshold 238] [--feather 1.0]
Requiere: pillow, numpy, scipy
"""
import argparse
from pathlib import Path

import numpy as np
from PIL import Image
from scipy import ndimage


def remove_background(img: Image.Image, threshold: int, feather: float) -> Image.Image:
    rgb = np.asarray(img.convert("RGB")).astype(np.float32)
    near_white = rgb.min(axis=2) >= threshold
    labels, _ = ndimage.label(near_white)
    border = np.unique(np.concatenate([labels[0], labels[-1], labels[:, 0], labels[:, -1]]))
    background = np.isin(labels, border[border != 0])
    # Un píxel "casi blanco" apenas por debajo del umbral junto al fondo también es borde: se agranda 1 px.
    background = ndimage.binary_dilation(background, iterations=1) & (rgb.min(axis=2) >= threshold - 25)
    alpha = 1.0 - ndimage.gaussian_filter(background.astype(np.float32), feather)
    alpha = np.where(background & (alpha > 0.98), 0.0, alpha).clip(0, 1)
    # Descontamina el borde: lo que era mezcla con blanco vuelve a su color propio.
    a = np.maximum(alpha[..., None], 1e-3)
    fg = np.where(alpha[..., None] < 1.0, (rgb - 255.0 * (1 - a)) / a, rgb).clip(0, 255)
    return Image.fromarray(np.dstack([fg, alpha * 255]).astype(np.uint8), "RGBA")


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("src", type=Path)
    ap.add_argument("dst", type=Path)
    ap.add_argument("--threshold", type=int, default=238)
    ap.add_argument("--feather", type=float, default=1.0)
    args = ap.parse_args()
    out = remove_background(Image.open(args.src), args.threshold, args.feather)
    args.dst.parent.mkdir(parents=True, exist_ok=True)
    out.save(args.dst)
    print(f"{args.dst} ({out.width}x{out.height})")


if __name__ == "__main__":
    main()
