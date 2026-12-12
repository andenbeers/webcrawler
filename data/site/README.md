# Sample data: synthetic fixture site

A small made-up website for testing the crawler offline. Every file in this
folder is served as `http://fixture.test/` + its path (so `products/item1.html`
is `http://fixture.test/products/item1.html`). It contains no real or personal
data. The expected output of a full crawl is in `../sample-report.txt`.

Seed URL: `http://fixture.test/index.html`

## How `FixtureFetcher` serves it

- File exists: status 200 and its contents.
- File does not exist (for example `missing.html`): status 404.
- `redirect.html` is a redirect-like page (meta refresh plus a link) served as a
  normal 200. Real HTTP redirects are tested with a loopback server.
- Any host other than `fixture.test` gets 404.

## What each page tests

| Page | Tests |
|---|---|
| `index.html` | Seed. Fragment duplicate, outside-domain link, 404 link, redirect, deep chain |
| `about.html` | Cycle back to seed, self-link, root-relative link (`/index.html`) |
| `contact.html` | `mailto:`, `tel:`, `javascript:` links that must be skipped |
| `products/list.html` | Relative links (`item1.html`, `./`, `../`), uppercase host + default port, query string |
| `products/item1.html`, `item2.html` | Two-page cycle |
| `products/item2.html` | Link into `/private/`, which `robots.txt` disallows |
| `blog/post1.html` | Malformed HTML (unclosed tags), links must still be found |
| `blog/post2.html` | No `<title>`, empty href, `#`, fragment-only link, `<a>` with no href |
| `redirect.html` | Redirect-like page |
| `deep/level1..5.html` | A chain for testing the max depth limit |
| `private/secret.html` | Must never be fetched if robots.txt is respected |
| `missing.html` | Does not exist on purpose (404) |

## Expected BFS crawl

Assumptions: fragments removed, query strings removed, same-domain only,
robots.txt respected, no depth or page limit, redirect.html treated as a normal page.

| # | URL | Depth | Result |
|---|---|---|---|
| 1 | /index.html | 0 | 200 |
| 2 | /about.html | 1 | 200 |
| 3 | /products/list.html | 1 | 200 |
| 4 | /blog/post1.html | 1 | 200 |
| 5 | /missing.html | 1 | 404 (failed) |
| 6 | /redirect.html | 1 | 200 |
| 7 | /deep/level1.html | 1 | 200 |
| 8 | /contact.html | 2 | 200 |
| 9 | /products/item1.html | 2 | 200 |
| 10 | /products/item2.html | 2 | 200 |
| 11 | /blog/post2.html | 2 | 200 |
| 12 | /deep/level2.html | 2 | 200 |
| 13 | /deep/level3.html | 3 | 200 |
| 14 | /deep/level4.html | 4 | 200 |
| 15 | /deep/level5.html | 5 | 200 |

Never fetched: `https://www.example.org/` (outside domain) and
`/private/secret.html` (robots.txt). `mailto:`, `tel:` and `javascript:` links are skipped.

Query strings are dropped by the crawler. Keeping them would make
`/products/item1.html?ref=list` a separate URL at depth 2.

### With limits

- `maxDepth = 2`: pages 1–12 are fetched. `level3.html` is never enqueued.
- `maxPages = 5`: only pages 1–5 are fetched, in that order.
