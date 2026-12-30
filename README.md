# ci-tester

Standalone GitHub Actions / desktop-JVM test harnesses for [PaperKnife+](../PaperKnifePlus)
functionality. Each tool lives in its own subfolder so the repo can host multiple
independent test suites.

| Folder | Tool | What it tests |
|--------|------|---------------|
| [`word-pdf/`](word-pdf/README.md) | PDF → Word conversion | Compiles PaperKnife+'s real `data/docx` core from the public `develop` branch, converts real PDF fixtures on a desktop JVM and renders source-vs-converted previews. |

The harnesses are test code only and are provided under GPL-3.0. PaperKnife+
itself and third-party dependencies keep their own licenses; see each folder's
README for details.
