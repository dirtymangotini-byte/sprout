#!/usr/bin/env python3
import glob
import os
import sys

from PIL import Image


def main():
    if len(sys.argv) != 3:
        print("usage: shrink_screenshots.py <src_dir> <dst_dir>", file=sys.stderr)
        sys.exit(2)
    src, dst = sys.argv[1], sys.argv[2]
    os.makedirs(dst, exist_ok=True)
    for name in os.listdir(dst):
        if name.lower().endswith((".png", ".jpg", ".jpeg", ".webp")):
            os.remove(os.path.join(dst, name))
    for path in sorted(glob.glob(os.path.join(src, "*"))):
        if not os.path.isfile(path):
            continue
        try:
            with Image.open(path) as im:
                w, h = im.size
                if w > 640:
                    ratio = 640 / w
                    im = im.resize((640, int(h * ratio)), Image.LANCZOS)
                outname = os.path.splitext(os.path.basename(path))[0] + ".webp"
                im.save(os.path.join(dst, outname), "WEBP", quality=70, method=6)
            print("shrunk:", path)
        except Exception as exc:
            print("skip:", path, exc)


if __name__ == "__main__":
    main()
