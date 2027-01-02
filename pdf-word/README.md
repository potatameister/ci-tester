# pdf-word — PaperKnife+ PDF → Word JVM harness

This folder tests the **real PaperKnife+ PDF → DOCX conversion core** on a
desktop JVM (no Android device/emulator, no emulator, no Android SDK) using the
same public sources as the app.

GitHub Actions checks out
[`potatameister/PaperKnifePlus`](https://github.com/potatameister/PaperKnifePlus)
at `develop` into the repo-root `upstream/` directory, compiles these six
upstream files with a small set of JVM shims for `android.graphics.*`:

- `data/docx/DocxWriter.kt`
- `data/docx/PdfTextLayout.kt`
- `data/docx/PdfPageLayout.kt`
- `data/docx/PdfFontStyle.kt`
- `data/docx/PdfFigures.kt`
- `data/docx/PdfToDocx.kt`

`DocxToPdfConverter.kt` is intentionally excluded (it is the reverse direction
and is not part of this test).

## How the conversion pipeline is tested

1. `scripts/render_pages.py` rasterizes each input PDF at 150 dpi with
   **pypdfium2** (PDFium — the same rendering engine Android's `PdfRenderer`
   uses) to display-oriented `page-000.png`, `page-001.png`, ... images.
2. `citest.MainKt` loads the PDF with PDFBox-Android
   (`PDDocument.load(FileInputStream)`) and calls `PdfToDocx.convert(...)` with a
   `pageBitmapProvider` that loads those PNGs through Java `ImageIO` into the
   shim `android.graphics.Bitmap`, exactly like the app supplies rendered page
   bitmaps. The resulting model is written with `DocxWriter.write(...)`.
3. LibreOffice headless converts the generated `.docx` back to `.pdf`.
4. `scripts/make_previews.py` renders both PDFs at 150 dpi with pypdfium2 and
   writes per-page source, converted and labeled side-by-side comparison PNGs.
5. The workflow uploads `output/**` (`.docx`, `.pdf`) and `preview/**` as the
   `converter-output` artifact.

The shims in `src/main/kotlin/android/**` implement only the Android surface
referenced by the upstream converter and PDFBox-Android 2.0.27.0:
`Bitmap` (ARGB pixel backing, crops, scaling, raw pixel buffers, PNG/JPEG
compression via ImageIO), `Canvas` (SRC_OVER blending, bitmap/rect/path
drawing and simple transforms), `Paint`, `Color`, `Rect`, `RectF`, `Point`,
`PointF`, `Path`, `Region`, `Matrix`, `ColorSpace`, `PathEffect`,
`DashPathEffect`, `BitmapFactory`, `android.util.Log`, `android.os.Build` and a
compile-only `android.graphics.pdf.PdfRenderer` stub.

PDFBox-Android's AAR `assets/` resources are repackaged into
`libs/pdfbox-resources.jar` so PDFBox's non-Android resource fallback
(`Class.getResourceAsStream`) can load CMaps, glyph lists, AFM metrics and
`BidiMirroring.txt` on the desktop JVM.

## Repository layout

```
pdf-word/
├── README.md
├── fixtures/                 # committed test input PDFs + provenance README
├── scripts/
│   ├── render_pages.py       # pypdfium2 PDF -> page-XXX.png
│   └── make_previews.py      # source vs converted previews (Pillow)
└── src/main/kotlin/
    ├── android/...           # minimal desktop JVM shims
    └── citest/Main.kt        # CLI: <input.pdf> <output.docx> <pagesDir>
```

The GitHub Actions workflow lives at the repo root in
`.github/workflows/pdf-word.yml` (with `working-directory: pdf-word`). Other
tools can be added later as sibling folders under the repo root with their own
workflow/setup; the shared `.gitignore` already ignores generated
`libs/`, `build/`, `pages/`, `output/`, `preview/` and `upstream/` directories
anywhere in the repo.

## Run locally

Prerequisites: JDK 17+, Python 3 with `pypdfium2` and `pillow`, a Kotlin 2.x
compiler (`kotlinc`), and a checkout of PaperKnifePlus `develop` next to this
repo (here `../PaperKnife-develop`, or pass any path in `UPSTREAM_DIR`). For
end-to-end previews you also need LibreOffice (`soffice`).

```bash
cd pdf-word
python3 -m pip install pypdfium2 pillow

# 1. Fetch PDFBox-Android 2.0.27.0 + its POM dependencies into libs/
mkdir -p libs
base="https://repo1.maven.org/maven2"
curl -fsSL -o libs/pdfbox-android-2.0.27.0.aar \
  "$base/com/tom-roush/pdfbox-android/2.0.27.0/pdfbox-android-2.0.27.0.aar"
unzip -p libs/pdfbox-android-2.0.27.0.aar classes.jar > libs/pdfbox-android-2.0.27.0.jar
rm -rf build/aar-assets && mkdir -p build/aar-assets
unzip -q -o libs/pdfbox-android-2.0.27.0.aar 'assets/*' -d build/aar-assets
(cd build/aar-assets/assets && jar cf ../../../libs/pdfbox-resources.jar com)
rm -rf build/aar-assets
for spec in \
  org/bouncycastle/bcprov-jdk15to18/1.72/bcprov-jdk15to18-1.72.jar \
  org/bouncycastle/bcpkix-jdk15to18/1.72/bcpkix-jdk15to18-1.72.jar \
  org/bouncycastle/bcutil-jdk15to18/1.72/bcutil-jdk15to18-1.72.jar; do
  curl -fsSL -o "libs/$(basename "$spec")" "$base/$spec"
done

# 2. Compile shims first, then CLI + upstream docx core
UPSTREAM_DIR="../PaperKnife-develop/app/src/main/java/com/paperknifeplus/app/data/docx"
CP="$(find libs -maxdepth 1 -name '*.jar' | sort | tr '\n' ':')"
mkdir -p build/shims
kotlinc -jvm-target 17 -cp "$CP" -d build/shims \
  $(find src/main/kotlin/android -name '*.kt' | sort)
kotlinc -jvm-target 17 -include-runtime -cp "$CP:build/shims" -d build/converter.jar \
  $(find src/main/kotlin/citest -name '*.kt' | sort) \
  "$UPSTREAM_DIR/DocxWriter.kt" "$UPSTREAM_DIR/PdfTextLayout.kt" \
  "$UPSTREAM_DIR/PdfPageLayout.kt" "$UPSTREAM_DIR/PdfFontStyle.kt" \
  "$UPSTREAM_DIR/PdfFigures.kt" "$UPSTREAM_DIR/PdfToDocx.kt"

# 3. Convert a fixture (page images must exist for every page)
python3 scripts/render_pages.py fixtures/tracemonkey.pdf pages/tracemonkey 150
java -cp "build/converter.jar:build/shims:$CP" citest.MainKt \
  fixtures/tracemonkey.pdf output/tracemonkey.docx pages/tracemonkey

# 4. Optional: DOCX -> PDF previews (needs LibreOffice)
soffice --headless --convert-to pdf --outdir output output/tracemonkey.docx
python3 scripts/make_previews.py \
  --source fixtures/tracemonkey.pdf \
  --converted output/tracemonkey.pdf \
  --outdir preview/tracemonkey --max-pages 3
```

CLI exit codes: `2` for bad arguments/missing input/missing page PNGs, `1` for
PDF load / conversion / image failure, `0` on success.

## CI

Workflow: `.github/workflows/pdf-word.yml` on `ubuntu-latest`.

- Triggers: `push`, `workflow_dispatch`.
- Checks out this repo and `potatameister/PaperKnifePlus@develop` into `upstream`.
- Uses Temurin JDK 17, Python 3.11, `pypdfium2` + `pillow`.
- Downloads PDFBox-Android 2.0.27.0 AAR (and BouncyCastle POM dependencies),
  Kotlin compiler 2.2.10, and installs `libreoffice-writer` + `fonts-liberation`.
- Compiles the harness and upstream converter core, then processes every
  `fixtures/*.pdf`: renders pages, runs `citest.MainKt`, converts DOCX → PDF
  with LibreOffice, and generates up to 3 preview pages per fixture.
- Uploads artifact `converter-output` with `pdf-word/output/**` and
  `pdf-word/preview/**`.

### Fixture set

All fixtures are discovered via the `fixtures/*.pdf` glob (no explicit file
lists): 5 original fixtures plus 7 open-license additions — single-column
PLOS ONE article (`plos-smartphone.pdf`), two-column MDPI article
(`mdpi-ac-motor.pdf`), fillable IRS W-9 form (`irs-w9.pdf`), 6-page USGS fact
sheet with maps/tables (`usgs-africa-minerals.pdf`), a 16:9 landscape NIST
slide deck (`nist-devops-slides.pdf`), and a 14-page two-column GMD article
with equations/figures (`gmd-lambda-pflotran.pdf`), and a 13-page text-based
USPTO patent with drawing sheets, line-numbered two-column description and
claims (`uspto-us10000000b2.pdf`). See `fixtures/README.md`
for source URLs, licenses, page counts and SHA-256 checksums.

### Focus-diff artifact

For `uspto-us10000000b2.pdf` the workflow also builds a compact `focus/`
directory (uploaded as artifact `focus-diff`): `lo.pdf` and `gdocs.pdf` copies
of the converted outputs (Ghostscript-downsampled to keep the artifact small,
since the converted patent expands to 48–60 pages with large figure bitmaps)
plus `page-XX-compare.jpg` side-by-side source vs LibreOffice renders for every
page at 80 dpi, JPEG quality 55. The focus fixture is selected by the job-level
`FOCUS_FIXTURE` variable in the workflow (only one focus fixture at a time).

## Approximation notes & limitations

- The harness tests the textual/layout/figure DOCX generation path and the
  actual upstream code; it does not run Android UI or native `PdfRenderer`.
  Page rasterization comes from pypdfium2/PDFium at 150 dpi.
- `Canvas` alpha blending, crops, pixel-buffer formats (RGBA byte order for
  `ARGB_8888`, alpha-only for `ALPHA_8`), PNG/JPEG output and scaling are
  implemented functionally. `Path`/`Region` geometry and clipping are
  approximated by bounds; PDFBox's own fallback `PageDrawer` rasterizer (only
  used if the page-bitmap provider returns nothing) is coarse.
- LibreOffice's rendering of the generated DOCX may differ slightly from
  Microsoft Word (fonts/line breaking), so preview differences are a visual
  smoke test rather than pixel-exact regression assertions.
- Fixtures are committed under `fixtures/`; see `fixtures/README.md` for
  sources and licenses.

## License

This test harness (`pdf-word/` and the workflow) is provided under
**GPL-3.0**. Upstream PaperKnife+ code is fetched at CI time and keeps its own
license; PDFBox-Android and its dependencies (Apache-2.0 / BouncyCastle) and
the test PDF fixtures keep their respective licenses listed in
`fixtures/README.md`.
