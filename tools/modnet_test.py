"""Chạy thử MODNet (ONNX) trên ảnh chân dung công khai, xuất ảnh so sánh."""
import sys
import time

import numpy as np
import onnxruntime as ort
from PIL import Image
from skimage import data


def run(model_path, img, size=512):
    sess = ort.InferenceSession(model_path, providers=["CPUExecutionProvider"])
    inp = sess.get_inputs()[0]
    out = sess.get_outputs()[0]
    print(f"::notice::{model_path} input={inp.name}{inp.shape} {inp.type} output={out.name}{out.shape}")
    w, h = img.size
    s = size / max(w, h)
    nw, nh = max(32, int(round(w * s / 32)) * 32), max(32, int(round(h * s / 32)) * 32)
    x = np.asarray(img.convert("RGB").resize((nw, nh), Image.BILINEAR), np.float32) / 255.0
    x = (x - 0.5) / 0.5
    x = x.transpose(2, 0, 1)[None]
    t = time.time()
    m = sess.run([out.name], {inp.name: x})[0]
    dt = time.time() - t
    m = np.squeeze(m)
    print(f"::notice::{model_path} {nw}x{nh} {dt*1000:.0f} ms, range {m.min():.3f}..{m.max():.3f}")
    a = Image.fromarray((np.clip(m, 0, 1) * 255).astype(np.uint8)).resize((w, h), Image.BILINEAR)
    return a


def comp(img, a, color):
    bg = Image.new("RGB", img.size, color)
    return Image.composite(img.convert("RGB"), bg, a)


if __name__ == "__main__":
    img = Image.fromarray(data.astronaut())
    tiles = [img]
    for mp in sys.argv[1:]:
        a = run(mp, img)
        tiles += [a.convert("RGB"), comp(img, a, (66, 142, 218))]
    W = sum(t.width for t in tiles)
    out = Image.new("RGB", (W, img.height), "white")
    x = 0
    for t in tiles:
        out.paste(t, (x, 0)); x += t.width
    out.save("modnet_test.jpg", quality=88)
