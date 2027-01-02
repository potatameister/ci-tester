#!/usr/bin/env python3
"""Build a compact focus-diff directory for a single fixture.

Usage:
  python3 scripts/make_focus.py --fixture fixtures/foo.pdf \
      --lo output/foo.pdf --gdocs gdocs/foo.pdf --outdir focus \
      [--dpi 100] [--quality 65]

Writes:
  <outdir>/lo.pdf                 copy of the LibreOffice-rendered PDF
  <outdir>/gdocs.pdf              copy of the Google Docs-rendered PDF
  <outdir>/page-XX-compare.jpg    side-by-side source | LibreOffice render
                                  for every page (zero-based XX), at --dpi
                                  and JPEG --quality (small enough to inspect
                                  without downloading large artifacts)

If the documents have different page counts, every page up to the longest
document gets an entry and missing panels are drawn as placeholders.
"""

import argparse
import os
import shutil
import sys


def parse_args(argv):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--fixture", required=True, help="Source fixture PDF")
    parser.add_argument("--lo", required=True, help="LibreOffice converted PDF")
    parser.add_argument("--gdocs", required=True, help="Google Docs converted PDF")
    parser.add_argument("--outdir", required=True, help="Output focus directory")
    parser.add_argument("--dpi", type=float, default=100.0, help="Render DPI (default: 100)")
    parser.add_argument("--quality", type=int, default=65, help="JPEG quality (default: 65)")
    return parser.parse_args(argv)


def to_rgb_on_white(image):
    from PIL import Image

    if image.mode == "RGB":
        return image.copy()
    if image.mode in ("RGBA", "LA", "PA") or "transparency" in image.info:
        rgba = image.convert("RGBA")
        background = Image.new("RGB", rgba.size, (255, 255, 255))
        background.paste(rgba, mask=rgba.split()[3])
        return background
    return image.convert("RGB")


def load_font(size):
    from PIL import ImageFont

    try:
        return ImageFont.load_default(size=size)
    except TypeError:
        return ImageFont.load_default()


def make_placeholder(size, message, font):
    from PIL import Image, ImageDraw

    width, height = size
    image = Image.new("RGB", (width, height), (248, 248, 248))
    draw = ImageDraw.Draw(image)
    draw.rectangle([(6, 6), (width - 7, height - 7)], outline=(190, 190, 190), width=2)
    try:
        bbox = draw.textbbox((0, 0), message, font=font)
        tw = bbox[2] - bbox[0]
        th = bbox[3] - bbox[1]
        draw.text(((width - tw) / 2, (height - th) / 2), message, font=font, fill=(110, 110, 110))
    except Exception:
        draw.text((12, 12), message, fill=(110, 110, 110))
    return image


def render_page(pdf, page_index, scale):
    page = None
    bitmap = None
    try:
        page = pdf[page_index]
        bitmap = page.render(scale=scale)
        return to_rgb_on_white(bitmap.to_pil())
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


def build_compare(page_index, source_image, converted_image, font):
    from PIL import Image, ImageDraw

    header_height = 34
    margin = 8
    gap = 12
    source_width, source_height = source_image.size
    converted_width, converted_height = converted_image.size
    content_height = max(source_height, converted_height)
    canvas_width = margin * 2 + source_width + gap + converted_width
    canvas_height = header_height + content_height + margin
    canvas = Image.new("RGB", (canvas_width, canvas_height), (255, 255, 255))
    draw = ImageDraw.Draw(canvas)

    page_label = page_index + 1
    draw.text((margin, 8), f"Source - page {page_label}", fill=(25, 25, 25), font=font)
    converted_x = margin + source_width + gap
    draw.text(
        (converted_x, 8),
        f"LibreOffice - page {page_label}",
        fill=(25, 25, 25),
        font=font,
    )
    canvas.paste(source_image, (margin, header_height))
    canvas.paste(converted_image, (converted_x, header_height))

    draw.rectangle(
        [margin - 1, header_height - 1, margin + source_width, header_height + source_height],
        outline=(170, 170, 170),
        width=1,
    )
    draw.rectangle(
        [
            converted_x - 1,
            header_height - 1,
            converted_x + converted_width,
            header_height + converted_height,
        ],
        outline=(170, 170, 170),
        width=1,
    )
    separator_x = margin + source_width + gap // 2
    draw.line([(separator_x, 4), (separator_x, canvas_height - 4)], fill=(120, 120, 120), width=2)
    return canvas


def cleanup_old_pages(outdir):
    if not os.path.isdir(outdir):
        return
    for name in os.listdir(outdir):
        if name.startswith("page-") and name.endswith("-compare.jpg"):
            try:
                os.remove(os.path.join(outdir, name))
            except OSError:
                pass


def main(argv=None):
    args = parse_args(sys.argv[1:] if argv is None else argv)
    try:
        import pypdfium2 as pdfium
    except ImportError:
        print("Error: pypdfium2 is required (pip install pypdfium2 pillow)", file=sys.stderr)
        return 1
    if args.dpi <= 0:
        print(f"Error: dpi must be positive, got {args.dpi}", file=sys.stderr)
        return 2
    if not (1 <= args.quality <= 95):
        print(f"Error: quality must be in 1..95, got {args.quality}", file=sys.stderr)
        return 2

    paths = {}
    for label, path in (
        ("fixture", args.fixture),
        ("lo", args.lo),
        ("gdocs", args.gdocs),
    ):
        abs_path = os.path.abspath(path)
        if not os.path.isfile(abs_path):
            print(f"Error: {label} PDF not found: {abs_path}", file=sys.stderr)
            return 2
        paths[label] = abs_path

    docs = {}
    try:
        for label in ("fixture", "lo", "gdocs"):
            try:
                docs[label] = pdfium.PdfDocument(paths[label])
            except Exception as exc:
                print(f"Error: failed to open {label} PDF {paths[label]}: {exc}", file=sys.stderr)
                return 1

        counts = {label: len(doc) for label, doc in docs.items()}
        total_pages = max(counts.values())
        if total_pages == 0:
            print("Error: all PDFs have zero pages", file=sys.stderr)
            return 1
        if len(set(counts.values())) != 1:
            print(f"Note: page count mismatch {counts}; padding shorter documents", file=sys.stderr)

        os.makedirs(args.outdir, exist_ok=True)
        cleanup_old_pages(args.outdir)
        shutil.copyfile(paths["lo"], os.path.join(args.outdir, "lo.pdf"))
        shutil.copyfile(paths["gdocs"], os.path.join(args.outdir, "gdocs.pdf"))

        scale = args.dpi / 72.0
        font = load_font(16)
        small_font = load_font(14)
        default_size = (827, 1170)  # A4 at 100 dpi fallback
        total_bytes = 0
        for page_index in range(total_pages):
            panels = {}
            for label in ("fixture", "lo"):
                image = None
                error = None
                if page_index < counts[label]:
                    try:
                        image = render_page(docs[label], page_index, scale)
                    except Exception as exc:
                        error = exc
                panels[label] = (image, error)

            fallback = default_size
            for label in ("fixture", "lo"):
                image = panels[label][0]
                if image is not None:
                    fallback = image.size
                    break

            for label, missing_msg in (
                ("fixture", f"Source has no page {page_index + 1}"),
                ("lo", f"LibreOffice has no page {page_index + 1}"),
            ):
                image, error = panels[label]
                if image is None:
                    message = missing_msg if page_index >= counts[label] else f"Render failed: {error}"
                    panels[label] = (make_placeholder(fallback, message, small_font), error)
                    print(f"Warning: page {page_index + 1} {label} padded ({message})", file=sys.stderr)

            compare = build_compare(
                page_index, panels["fixture"][0], panels["lo"][0], font
            )
            compare_path = os.path.join(args.outdir, f"page-{page_index:02d}-compare.jpg")
            compare.save(
                compare_path,
                format="JPEG",
                quality=args.quality,
                optimize=True,
                progressive=True,
            )
            total_bytes += os.path.getsize(compare_path)

        for name in ("lo.pdf", "gdocs.pdf"):
            total_bytes += os.path.getsize(os.path.join(args.outdir, name))
        print(
            f"Wrote {total_pages} focus page(s) to {args.outdir} "
            f"(source={counts['fixture']}, lo={counts['lo']}, gdocs={counts['gdocs']}, "
            f"dpi={args.dpi:g}, quality={args.quality}, total={total_bytes / (1024 * 1024):.2f} MiB)"
        )
        return 0
    finally:
        for doc in docs.values():
            try:
                doc.close()
            except Exception:
                pass


if __name__ == "__main__":
    sys.exit(main())
