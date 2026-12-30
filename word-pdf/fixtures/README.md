# Test fixtures

These PDFs are committed so CI does not depend on external downloads. They are
public test documents from the listed upstream projects and retain their
original licenses.

| File | Source URL | License | Notes |
|------|------------|---------|-------|
| `tracemonkey.pdf` | https://raw.githubusercontent.com/mozilla/pdf.js/master/web/compressed.tracemonkey-pldi-09.pdf | Apache-2.0 (pdf.js repository; paper © its authors) | 14-page academic paper with text, figures and images; trace-monkey PLDI'09. |
| `tamreview.pdf` | https://raw.githubusercontent.com/mozilla/pdf.js/master/test/pdfs/TAMReview.pdf | Apache-2.0 (pdf.js repository; document © its authors) | 23-page text-heavy working paper. |
| `rotation.pdf` | https://raw.githubusercontent.com/apache/pdfbox/trunk/pdfbox/src/test/resources/input/rotation.pdf | Apache-2.0 (Apache PDFBox) | 2 pages; page 2 has `/Rotate 90` (display-oriented landscape render). |
| `images.pdf` | https://raw.githubusercontent.com/mozilla/pdf.js/master/test/pdfs/images.pdf | Apache-2.0 (pdf.js repository) | 1 page with embedded images/forms. |
| `sample-one-page.pdf` | https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf | W3C public test file ("Dummy PDF file") | 1-page minimal PDF. |

SHA-256 checksums:

```
f7a44ca650d951cfea007440cda297dabbf2cf0c8f77a948a580cc0e99496725  images.pdf
5087c2afe763d145537d652bb3bc6c321ace3a267b2679ae2c178add3ba7f1d9  rotation.pdf
3df79d34abbca99308e79cb94461c1893582604d68329a41fd4bec1885e6adb4  sample-one-page.pdf
a6db6d2f5e4f97e1e28a5919a875a40b89e38d0229b33cc023ca4d353f3ab3ec  tamreview.pdf
3662ff519e485810520552bf301d8c3b2b917fd2f83303f4965d7abed367e113  tracemonkey.pdf
```
