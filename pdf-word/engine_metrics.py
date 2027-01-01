#!/usr/bin/env python3
"""Compare page counts and text character counts across PDF → Word engines.

For each fixture in fixtures/*.pdf, compare:
  source  - fixtures/<fixture>.pdf
  lo      - output/<fixture>.pdf   (DOCX rendered by LibreOffice)
  gdocs   - gdocs/<fixture>.pdf    (DOCX rendered by Google Docs)

Prints METRIC lines to stdout and appends a Markdown table to
$GITHUB_STEP_SUMMARY when set. Uses pypdfium2 when available (installed by
the workflow for previews) and falls back to standard-library page counting.
Character counts exclude whitespace so renders are compared on visible text.
"""

import os
import re
import sys
from pathlib import Path


def open_pdf(path):
    import pypdfium2 as pdfium

    return pdfium.PdfDocument(str(path))


def measure_with_pdfium(path):
    doc = open_pdf(path)
    try:
        pages = len(doc)
        chars = 0
        for index in range(pages):
            page = None
            textpage = None
            try:
                page = doc[index]
                textpage = page.get_textpage()
                try:
                    text = textpage.get_text_range()
                except AttributeError:
                    text = textpage.get_text_bounded()
                chars += sum(1 for ch in text if not ch.isspace())
            finally:
                if textpage is not None:
                    try:
                        textpage.close()
                    except Exception:
                        pass
                if page is not None:
                    try:
                        page.close()
                    except Exception:
                        pass
        return pages, chars
    finally:
        try:
            doc.close()
        except Exception:
            pass


def measure_fallback(path):
    data = path.read_bytes()
    pages = len(re.findall(rb"/Type\s*/Page\b(?!s)", data))
    return pages, None


def measure(path):
    """Return (pages, chars), or None when the file does not exist."""
    if not path.is_file():
        return None
    try:
        return measure_with_pdfium(path)
    except ImportError:
        return measure_fallback(path)


def page_char_counts(path):
    """Return per-page visible character counts, or None on failure."""
    if not path.is_file():
        return None
    doc = None
    try:
        doc = open_pdf(path)
        counts = []
        for index in range(len(doc)):
            page = None
            textpage = None
            try:
                page = doc[index]
                textpage = page.get_textpage()
                try:
                    text = textpage.get_text_range()
                except AttributeError:
                    text = textpage.get_text_bounded()
                counts.append(sum(1 for ch in text if not ch.isspace()))
            except Exception:
                counts.append(-1)
            finally:
                if textpage is not None:
                    try:
                        textpage.close()
                    except Exception:
                        pass
                if page is not None:
                    try:
                        page.close()
                    except Exception:
                        pass
        return counts
    except Exception:
        return None
    finally:
        if doc is not None:
            try:
                doc.close()
            except Exception:
                pass


def fmt_value(value):
    return "missing" if value is None else str(value)


def fmt_chars(measurement):
    if measurement is None:
        return "missing"
    return "n/a" if measurement[1] is None else str(measurement[1])


def pos_geometry(path, page_number):
    """Return (first_y_top, last_y_top, nlines) for a 1-based page.

    Coordinates are top-origin points derived from pdfium character boxes.
    Returns None when the file/page cannot be read.
    """
    if not path.is_file():
        return None
    doc = None
    page = None
    textpage = None
    try:
        doc = open_pdf(path)
        if page_number < 1 or page_number > len(doc):
            return None
        page = doc[page_number - 1]
        width, height = page.get_size()
        textpage = page.get_textpage()
        count = textpage.count_chars()
        rows = []
        for index in range(count):
            try:
                char = textpage.get_text_range(index, 1)
            except Exception:
                continue
            if not char or char.isspace():
                continue
            try:
                left, bottom, right, top = textpage.get_charbox(index)
            except Exception:
                continue
            y_top = height - bottom
            if y_top != y_top:  # NaN guard
                continue
            rows.append(y_top)
        if not rows:
            return None
        rows.sort()
        lines = []
        for y in rows:
            if lines and abs(y - lines[-1]) <= 1.5:
                continue
            lines.append(y)
        return lines[0], lines[-1], len(lines)
    except Exception:
        return None
    finally:
        if textpage is not None:
            try:
                textpage.close()
            except Exception:
                pass
        if page is not None:
            try:
                page.close()
            except Exception:
                pass
        if doc is not None:
            try:
                doc.close()
            except Exception:
                pass


def main():
    fixtures_dir = Path("fixtures")
    output_dir = Path("output")
    gdocs_dir = Path("gdocs")
    fixtures = sorted(fixtures_dir.glob("*.pdf"))
    if not fixtures:
        print(f"metrics: Error: no fixture PDFs found in {fixtures_dir.resolve()}", flush=True)
        return 1

    rows = []
    metric_lines = []
    for fixture_path in fixtures:
        fixture = fixture_path.stem
        source = measure(fixture_path)
        lo = measure(output_dir / f"{fixture}.pdf")
        gdocs = measure(gdocs_dir / f"{fixture}.pdf")

        source_pages = source[0] if source else None
        lo_pages = lo[0] if lo else None
        gdocs_pages = gdocs[0] if gdocs else None
        source_chars = source[1] if source else None
        lo_chars = lo[1] if lo else None
        gdocs_chars = gdocs[1] if gdocs else None

        page_match = (
            source_pages is not None
            and lo_pages is not None
            and gdocs_pages is not None
            and source_pages == lo_pages == gdocs_pages
        )
        line = (
            f"METRIC {fixture} "
            f"source={fmt_value(source_pages)} "
            f"lo={fmt_value(lo_pages)} "
            f"gdocs={fmt_value(gdocs_pages)} "
            f"chars_source={fmt_chars(source)} "
            f"chars_lo={fmt_chars(lo)} "
            f"chars_gdocs={fmt_chars(gdocs)} "
            f"page_match={'yes' if page_match else 'no'}"
        )
        print(line, flush=True)
        metric_lines.append(line)

        for engine, engine_path in (
            ("lo", output_dir / f"{fixture}.pdf"),
            ("gdocs", gdocs_dir / f"{fixture}.pdf"),
        ):
            for page_number in (1, 2):
                geometry = pos_geometry(engine_path, page_number)
                if geometry is None:
                    print(
                        f"POS {fixture} {engine} p{page_number} "
                        "first_y_top=missing last_y_top=missing nlines=missing",
                        flush=True,
                    )
                else:
                    first_y, last_y, nlines = geometry
                    print(
                        f"POS {fixture} {engine} p{page_number} "
                        f"first_y_top={first_y:.2f} last_y_top={last_y:.2f} "
                        f"nlines={nlines}",
                        flush=True,
                    )

        for engine, engine_path in (
            ("lo", output_dir / f"{fixture}.pdf"),
            ("gdocs", gdocs_dir / f"{fixture}.pdf"),
        ):
            counts = page_char_counts(engine_path)
            if counts is not None and source_pages is not None and len(counts) != source_pages:
                summary = " ".join(
                    f"p{index + 1}={count}" for index, count in enumerate(counts)
                )
                print(f"PAGECHARS {fixture} {engine} {summary}", flush=True)

        if source is None or lo is None or gdocs is None:
            status = "MISSING"
        elif page_match:
            status = "PASS"
        else:
            status = "DIFF"
        rows.append(
            (
                fixture,
                fmt_value(source_pages),
                fmt_value(lo_pages),
                fmt_value(gdocs_pages),
                fmt_value(lo_chars),
                fmt_value(gdocs_chars),
                status,
            )
        )

    summary_path = os.environ.get("GITHUB_STEP_SUMMARY", "").strip()
    if summary_path:
        summary = Path(summary_path)
        if summary.parent and str(summary.parent) not in ("", "."):
            summary.parent.mkdir(parents=True, exist_ok=True)
        markdown = [
            "## PDF → Word engine metrics",
            "",
            "| Fixture | Source pages | LO pages | GD pages | Chars LO | Chars GD | Status |",
            "| --- | ---: | ---: | ---: | ---: | ---: | --- |",
        ]
        for row in rows:
            markdown.append(
                f"| {row[0]} | {row[1]} | {row[2]} | {row[3]} | {row[4]} | {row[5]} | {row[6]} |"
            )
        markdown.append("")
        with summary.open("a", encoding="utf-8") as handle:
            handle.write("\n".join(markdown) + "\n")
        print(f"metrics: appended {len(rows)} row(s) to $GITHUB_STEP_SUMMARY", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
