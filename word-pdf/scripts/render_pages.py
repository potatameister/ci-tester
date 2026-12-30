#!/usr/bin/env python3
"""Render every page of a PDF to PNGs using pypdfium2 (display-oriented).

Usage: python3 scripts/render_pages.py <input.pdf> <outdir> [dpi=150]

Outputs page-000.png, page-001.png, ... at the requested DPI. Page rotation is
applied by pypdfium2 so the PNG dimensions match the PDF's display orientation
(the same orientation Android's PdfRenderer produces).
"""

import argparse
import os
import sys


def parse_args(argv):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input_pdf", help="Input PDF file")
    parser.add_argument("outdir", help="Directory for page PNGs")
    parser.add_argument("dpi", nargs="?", type=float, default=150.0, help="Render DPI (default: 150)")
    return parser.parse_args(argv)


def to_rgb_on_white(image):
    """Return an RGB PIL image, compositing any alpha channel on white."""
    try:
        from PIL import Image
    except ImportError as exc:
        raise RuntimeError("Pillow is required (pip install pillow)") from exc
    if image.mode == "RGB":
        return image.copy()
    if image.mode in ("RGBA", "LA", "PA") or "transparency" in image.info:
        rgba = image.convert("RGBA")
        background = Image.new("RGB", rgba.size, (255, 255, 255))
        background.paste(rgba, mask=rgba.split()[3])
        return background
    return image.convert("RGB")


def main(argv=None):
    args = parse_args(sys.argv[1:] if argv is None else argv)
    try:
        import pypdfium2 as pdfium
    except ImportError:
        print(
            "Error: pypdfium2 is required (pip install pypdfium2 pillow)",
            file=sys.stderr,
        )
        return 1

    input_path = os.path.abspath(args.input_pdf)
    if not os.path.isfile(input_path):
        print(f"Error: input PDF not found: {args.input_pdf}", file=sys.stderr)
        return 2
    if args.dpi <= 0:
        print(f"Error: dpi must be positive, got {args.dpi}", file=sys.stderr)
        return 2

    outdir = args.outdir
    os.makedirs(outdir, exist_ok=True)
    scale = args.dpi / 72.0

    try:
        pdf = pdfium.PdfDocument(input_path)
    except Exception as exc:
        print(f"Error: failed to open PDF {args.input_pdf}: {exc}", file=sys.stderr)
        return 1

    rendered = 0
    try:
        page_count = len(pdf)
        for page_index in range(page_count):
            page = None
            bitmap = None
            try:
                page = pdf[page_index]
                bitmap = page.render(scale=scale)
                pil_image = bitmap.to_pil()
                rgb_image = to_rgb_on_white(pil_image)
                out_path = os.path.join(outdir, f"page-{page_index:03d}.png")
                rgb_image.save(out_path, format="PNG")
                rendered += 1
            finally:
                if bitmap is not None:
                    try:
                        bitmap.close()
                    except Exception:
                        pass
                if page is not None:
                    try:
                        page.close()
                    except Exception:
                        pass
    except Exception as exc:
        print(f"Error: failed while rendering {args.input_pdf}: {exc}", file=sys.stderr)
        return 1
    finally:
        try:
            pdf.close()
        except Exception:
            pass

    print(
        f"Rendered {rendered} page(s) from {args.input_pdf} to {outdir} "
        f"at {args.dpi:g} dpi"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
