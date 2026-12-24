# /// script
# requires-python = ">=3.10,<3.14"
# dependencies = ["kokoro-onnx==0.6.1", "numpy", "truststore==0.10.4"]
# ///
"""Speaks one line with the free Kokoro voice model and saves it as a WAV file.

KathaReel runs this through "uv run --script", which installs the dependencies the first time.
"""
import argparse
import os
import shutil
import ssl
import sys
import urllib.request
import wave
from pathlib import Path

import numpy as np
import truststore
from kokoro_onnx import Kokoro

DOWNLOADS = "https://github.com/thewh1teagle/kokoro-onnx/releases/download/model-files-v1.0/"
MODEL = "kokoro-v1.0.int8.onnx"
VOICES = "voices-v1.0.bin"


def fetch(folder: Path, name: str) -> Path:
    """Downloads a model file once. The final name appears only when the download is complete."""
    file = folder / name
    if not file.exists():
        folder.mkdir(parents=True, exist_ok=True)
        part = folder / f"{name}.{os.getpid()}.part"
        # Python from python.org has no certificates of its own, so use the ones this computer trusts.
        trusted = truststore.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
        with urllib.request.urlopen(DOWNLOADS + name, context=trusted, timeout=60) as source, part.open("wb") as target:
            shutil.copyfileobj(source, target)
        part.replace(file)
    return file


def change_pitch(samples: np.ndarray, pitch: float) -> np.ndarray:
    """Playing faster raises the pitch. The line was spoken slower by the same factor, so its length stays right."""
    if pitch == 1.0:
        return samples
    positions = np.arange(0, len(samples) - 1, pitch)
    return np.interp(positions, np.arange(len(samples)), samples)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--text-file", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--model-folder", type=Path, required=True)
    parser.add_argument("--voice", required=True)
    parser.add_argument("--language", required=True)
    parser.add_argument("--speed", type=float, default=1.0)
    parser.add_argument("--pitch", type=float, default=1.0)
    args = parser.parse_args()

    model = Kokoro(str(fetch(args.model_folder, MODEL)), str(fetch(args.model_folder, VOICES)))
    text = args.text_file.read_text(encoding="utf-8")
    speed = min(2.0, max(0.5, args.speed / args.pitch))
    samples, rate = model.create(text, voice=args.voice, speed=speed, lang=args.language)
    samples = change_pitch(samples, args.pitch)
    with wave.open(str(args.output), "wb") as file:
        file.setnchannels(1)
        file.setsampwidth(2)
        file.setframerate(rate)
        file.writeframes((np.clip(samples, -1, 1) * 32767).astype("<i2").tobytes())


if __name__ == "__main__":
    sys.exit(main())
