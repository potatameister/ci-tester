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
| `plos-smartphone.pdf` | https://journals.plos.org/plosone/article/file?id=10.1371/journal.pone.0311248&type=printable | CC-BY 4.0 (PLOS ONE; © 2024 Le Steunf et al.) | 11-page single-column academic article with tables/figures (`10.1371/journal.pone.0311248`). |
| `mdpi-ac-motor.pdf` | https://www.mdpi.com/2079-9292/13/1/1/pdf | CC-BY 4.0 (MDPI Electronics 2024, 13, 1; Xu et al.) | 14-page two-column journal article with equations/figures (`10.3390/electronics13010001`). |
| `irs-w9.pdf` | https://www.irs.gov/pub/irs-pdf/fw9.pdf | U.S. Government work (public domain) | 6-page fillable IRS Form W-9 (Rev. March 2024) with boxes and instructions. |
| `usgs-africa-minerals.pdf` | https://pubs.usgs.gov/fs/2024/3029/fs20243029.pdf | U.S. Government work (public domain; USGS) | 6-page USGS Fact Sheet 2024-3029 with maps, charts and tables. |
| `nist-devops-slides.pdf` | https://www.nccoe.nist.gov/sites/default/files/2022-09/DevOps%2C%20Security%2C%20and%20Open%20Source%20Software.pdf | CC-BY-4.0 (stated in slides; individual images may have their own noted licenses) | 16-page 16:9 landscape slide deck (NIST NCCoE / Linux Foundation). |
| `gmd-lambda-pflotran.pdf` | https://gmd.copernicus.org/articles/17/8955/2024/gmd-17-8955-2024.pdf | CC-BY 4.0 ("This work is distributed under the Creative Commons Attribution 4.0 License"; © Author(s) 2024) | 14-page two-column GMD article (Muller et al., `10.5194/gmd-17-8955-2024`) with numbered equations, 8 figures, 1 table and running headers/page numbers. |
| `uspto-us10000000b2.pdf` | https://patentimages.storage.googleapis.com/c0/d5/f7/86ad5b42759506/US10000000.pdf (linked from https://patents.google.com/patent/US10000000B2/en) | U.S. Government work (public domain; USPTO patent publication, 17 U.S.C. §105) | 13-page text-based U.S. Patent US 10,000,000 B2 ("Coherent LADAR using intra-pixel quadrature detection", Marron, Jun. 19, 2018): front page, cited references, 6 drawing sheets (FIGS. 1A–4) and two-column description with line numbers (5, 10, 15, …), running headers and claims. Text-extractable (30,587 non-whitespace chars), unencrypted. |

SHA-256 checksums:

```
f7a44ca650d951cfea007440cda297dabbf2cf0c8f77a948a580cc0e99496725  images.pdf
b43532feb37e1179fa35f93fc9854a12786f846853bda2c7a078d0fd4ded2307  gmd-lambda-pflotran.pdf
2d420cbb4123dcf1fb82595b2359cfbb5d81f00b9df9d359fcc7af361d093f53  irs-w9.pdf
9568cf9ddfd09b921f95fef94a7a7fbb0b3db583773cb3cb13438c8552ac0df0  mdpi-ac-motor.pdf
48161d0f8e20b557b85ad95bba875996aa16f86de51643a1acb39f7cc80a954f  nist-devops-slides.pdf
6868c7e7e33df27e84473550a25f502ec8943de14e7a8d59480c7bda2513fee5  plos-smartphone.pdf
5087c2afe763d145537d652bb3bc6c321ace3a267b2679ae2c178add3ba7f1d9  rotation.pdf
3df79d34abbca99308e79cb94461c1893582604d68329a41fd4bec1885e6adb4  sample-one-page.pdf
a6db6d2f5e4f97e1e28a5919a875a40b89e38d0229b33cc023ca4d353f3ab3ec  tamreview.pdf
3662ff519e485810520552bf301d8c3b2b917fd2f83303f4965d7abed367e113  tracemonkey.pdf
3185017ddf5c7f09ba980363f19bb28184620b43f99de831342496c750c50b09  usgs-africa-minerals.pdf
010e13fe4e4aa974f8668e14a7a189e99755f4e993149f36e8ea5c47d696e861  uspto-us10000000b2.pdf
```
