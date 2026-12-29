"""Image loading and annotation for the desktop views."""
from pathlib import Path
from PIL import Image, ImageOps
import numpy as np


def load_image(path: str) -> np.ndarray:
    try:
        with Image.open(path) as image:
            if image.width * image.height > 40_000_000:
                raise ValueError("Image exceeds the 40 megapixel limit.")
            rgb = np.asarray(ImageOps.exif_transpose(image).convert("RGB"))
        return rgb[:, :, ::-1].copy()
    except Exception as exc:
        raise ValueError(f"Cannot open image {Path(path).name}: {exc}") from exc


def to_pil(image: np.ndarray) -> Image.Image:
    return Image.fromarray(image[:, :, ::-1])
