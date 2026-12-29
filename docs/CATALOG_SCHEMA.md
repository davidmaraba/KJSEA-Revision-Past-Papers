# Live KJSEA Catalogue Schema

Verified against `https://kjsea.jorabtravel.com/catalog.json` on **21 December 2026**.

## HTTP Response Headers Observed

- `HTTP/2 200`
- `content-type: application/json`
- `content-length: 4562`
- `last-modified: Mon, 21 Dec 2026 08:03:46 GMT`
- `cache-control: s-maxage=10`
- `accept-ranges: bytes`

## Exact Live JSON Structure

```json
{
  "version": 1,
  "lastUpdated": "2026-12-21",
  "subjects": [
    {
      "id": "integrated-science",
      "name": "Integrated Science",
      "category": "Sciences",
      "years": [
        {
          "year": 2025,
          "papers": [
            {
              "paper": 1,
              "pastPaper": "int_science/paper1/INTEGRATED-SCIENCE-PAPER-1.pdf",
              "markingScheme": "int_science/paper1/markingscheme/2025-integrated-science-paper-1-kjsea-past-paper-with-answers-and-marking-scheme-marking-scheme.pdf"
            },
            {
              "paper": 2,
              "pastPaper": "int_science/paper2/INT SCI PP2 KJSEA 2025.pdf",
              "markingScheme": "int_science/paper2/markingscheme/2025-integrated-science-paper-2-kjsea-past-paper-with-answers-and-marking-scheme-marking-scheme.pdf"
            }
          ]
        }
      ]
    }
  ]
}
```

## Differences from PRD Appendix A (Illustrative Example)

1. Top-level date field is `lastUpdated` (e.g. `"2026-12-21"`), not `updated_at`.
2. Subject objects include `category` (e.g. `"Sciences"`, `"Humanities"`, `"Languages"`, `"Technical"`).
3. Paper objects use numeric `paper` (e.g. `1`, `2`) and nullable relative path fields `pastPaper` and `markingScheme` instead of a nested `documents` array.
4. File sizes are not supplied in the catalogue JSON; the app reads `Content-Length` during HTTP download.
5. Relative paths contain **literal spaces** (e.g. `agriculture/AGR NUT KJSEA 2025.pdf`). `SafeUrlResolver` percent-encodes each path segment safely while preserving path separators and rejecting non-HTTPS / unsafe schemes.

## Deterministic Internal ID Mapping

Since the live schema does not provide separate IDs for papers or documents, IDs are derived deterministically (never from mutable display titles):

- Learning Area ID: `subject.id` (trimmed lowercase)
- Paper ID: `"${subject.id}-${year.year}-paper-${paper.paper}"`
- Document ID: `"${paperId}-question_paper"` or `"${paperId}-marking_scheme"`

## Live Endpoint Verification Summary (21 Dec 2026)

- Subjects: 9 (`agriculture`, `cre`, `creative-arts`, `english`, `integrated-science`, `kiswahili`, `mathematics`, `pre-technical-studies`, `social-studies`)
- Years: `2025`
- Papers: 10 (Integrated Science has Paper 1 and Paper 2)
- PDF documents: 20/20 verified `HTTP 200`, `content-type: application/pdf`
- Size range: ~12 KB (marking schemes) to ~20.3 MB (Agriculture & Nutrition QP)
