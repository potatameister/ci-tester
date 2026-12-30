#!/usr/bin/env python3
"""Create side-by-side source vs converted page previews.

Usage:
  python3 scripts/make_previews.py --source in.pdf --converted out.pdf \
      --outdir previews [--max-pages N] [--dpi 150]

For each page writes:
  page-XX-source.png     source PDF page rendered at DPI (zero-based XX)
  page-XX-converted.png  converted PDF page rendered at DPI
  page-XX-compare.png    labeled side-by-side comparison

If the two PDFs have different page counts, the shorter document is padded
with placeholder panels so every page gets all three images.
"""

import argparse
import os
import sys


def parse_args(argv):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True, help="Original/source PDF")
    parser.add_argument("--converted", required=True, help="Converted PDF (e.g. DOCX -> PDF)")
    parser.add_argument("--outdir", required=True, help="Output directory for preview PNGs")
    parser.add_argument("--max-pages", type=int, default=None, help="Limit number of pages")
    parser.add_argument("--dpi", type=float, default=150.0, help="Render DPI (default: 150)")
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


def centered_text(draw, box, text, font, fill):
    x0, y0, x1, y1 = box
    try:
        bbox = draw.textbbox((0, 0), text, font=font)
        tw = bbox[2] - bbox[0]
        th = bbox[3] - bbox[1]
        draw.text(
            (x0 + (x1 - x0 - tw) / 2, y0 + (y1 - y0 - th) / 2),
            text,
            font=font,
            fill=fill,
        )
    except Exception:
        draw.text((x0 + 10, y0 + 10), text, fill=fill)


def make_placeholder(size, message, font):
    from PIL import Image, ImageDraw

    width, height = size
    image = Image.new("RGB", (width, height), (248, 248, 248))
    draw = ImageDraw.Draw(image)
    draw.rectangle([(6, 6), (width - 7, height - 7)], outline=(190, 190, 190), width=2)
    centered_text(draw, (12, 12, width - 12, height - 12), message, font, (110, 110, 110))
    return image


def render_page(pdf, page_index, scale):
    page = None
    bitmap = None
    try:
        page = pdf[page_index]
        bitmap = page.render(scale=scale)
        pil_image = bitmap.to_pil()
        return to_rgb_on_white(pil_image)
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

    header_height = 46
    margin = 12
    gap = 24
    source_width, source_height = source_image.size
    converted_width, converted_height = converted_image.size
    content_height = max(source_height, converted_height)
    canvas_width = margin * 2 + source_width + gap + converted_width
    canvas_height = header_height + content_height + margin
    canvas = Image.new("RGB", (canvas_width, canvas_height), (255, 255, 255))
    draw = ImageDraw.Draw(canvas)

    page_label = page_index + 1
    draw.text(
        (margin, 12),
        f"Source - page {page_label}",
        fill=(25, 25, 25),
        font=font,
    )
    converted_x = margin + source_width + gap
    draw.text(
        (converted_x, 12),
        f"Converted - page {page_label}",
        fill=(25, 25, 25),
        font=font,
    )
    canvas.paste(source_image, (margin, header_height))
    canvas.paste(converted_image, (converted_x, header_height))

    # Light borders around each panel plus a visible separator in the gap.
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
    draw.line(
        [(separator_x, 6), (separator_x, canvas_height - 6)],
        fill=(120, 120, 120),
        width=2,
    )
    return canvas


def main(argv=None):
    args = parse_args(sys.argv[1:] if argv is None else argv)
    try:
        import pypdfium2 as pdfium
        from PIL import Image
    except ImportError as exc:
        print(
            "Error: pypdfium2 and Pillow are required "
            "(pip install pypdfium2 pillow)",
            file=sys.stderr,
        )
        return 1

    if args.dpi <= 0:
        print(f"Error: dpi must be positive, got {args.dpi}", file=sys.stderr)
        return 2
    if args.max_pages is not None and args.max_pages < 1:
        print(f"Error: --max-pages must be >= 1, got {args.max_pages}", file=sys.stderr)
        return 2

    source_path = os.path.abspath(args.source)
    converted_path = os.path.abspath(args.converted)
    for label, path in (("source", source_path), ("converted", converted_path)):
        if not os.path.isfile(path):
            print(f"Error: {label} PDF not found: {path}", file=sys.stderr)
            return 2

    try:
        source_pdf = pdfium.PdfDocument(source_path)
    except Exception as exc:
        print(f"Error: failed to open source PDF {args.source}: {exc}", file=sys.stderr)
        return 1
    try:
        converted_pdf = pdfium.PdfDocument(converted_path)
    except Exception as exc:
        print(f"Error: failed to open converted PDF {args.converted}: {exc}", file=sys.stderr)
        source_pdf.close()
        return 1

    scale = args.dpi / 72.0
    font = load_font(20)
    small_font = load_font(16)
    os.makedirs(args.outdir, exist_ok=True)

    try:
        source_count = len(source_pdf)
        converted_count = len(converted_pdf)
        if source_count == 0 and converted_count == 0:
            print("Error: both PDFs have zero pages", file=sys.stderr)
            return 1
        if source_count != converted_count:
            print(
                f"Note: page count mismatch (source={source_count}, "
                f"converted={converted_count}); padding shorter document",
                file=sys.stderr,
            )
        total_pages = max(source_count, converted_count)
        if args.max_pages is not None:
            total_pages = min(total_pages, args.max_pages)

        default_size = (1240, 1754)  # A4 at 150 dpi fallback
        for page_index in range(total_pages):
            source_error = None
            converted_error = None
            if page_index < source_count:
                try:
                    source_image = render_page(source_pdf, page_index, scale)
                except Exception as exc:
                    source_error = exc
                    source_image = None
            else:
                source_image = None
            if page_index < converted_count:
                try:
                    converted_image = render_page(converted_pdf, page_index, scale)
                except Exception as exc:
                    converted_error = exc
                    converted_image = None
            else:
                converted_image = None

            if source_image is not None:
                fallback_size = source_image.size
            elif converted_image is not None:
                fallback_size = converted_image.size
            else:
                fallback_size = default_size

            if source_image is None:
                if page_index >= source_count:
                    message = f"Source has no page {page_index + 1}"
                else:
                    message = f"Source render failed: {source_error}"
                source_image = make_placeholder(fallback_size, message, small_font)
                print(
                    f"Warning: page {page_index + 1} source padded ({message})",
                    file=sys.stderr,
                )
            if converted_image is None:
                if page_index >= converted_count:
                    message = f"Converted has no page {page_index + 1}"
                else:
                    message = f"Converted render failed: {converted_error}"
                converted_image = make_placeholder(fallback_size, message, small_font)
                print(
                    f"Warning: page {page_index + 1} converted padded ({message})",
                    file=sys.stderr,
                )

            source_name = os.path.join(args.outdir, f"page-{page_index:02d}-source.png")
            converted_name = os.path.join(args.outdir, f"page-{page_index:02d}-converted.png")
            compare_name = os.path.join(args.outdir, f"page-{page_index:02d}-compare.png")

            source_image.save(source_name, format="PNG")
            converted_image.save(converted_name, format="PNG")
            compare_image = build_compare(page_index, source_image, converted_image, font)
            compare_image.save(compare_name, format="PNG")

        print(
            f"Wrote {total_pages} page preview(s) to {args.outdir} "
            f"(source={source_count}, converted={converted_count})"
        )
        return 0
    except Exception as exc:
        print(f"Error: failed while building previews: {exc}", file=sys.stderr)
        return 1
    finally:
        try:
            source_pdf.close()
        except Exception:
            pass
        try:
            converted_pdf.close()
        except Exception:
            pass


if __name__ == "__main__":
    sys.exit(main())
