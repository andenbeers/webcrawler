# Fixture Site

A small offline website for testing the crawler. Pretend every file lives at
`http://fixture.test/` + its path here (so `products/item1.html` is
`http://fixture.test/products/item1.html`). Your `FixtureFetcher` maps a URL's
path to a file in this folder.

Seed URL: `http://fixture.test/index.html`

## Rules the FixtureFetcher should follow

- File exists: return status 200 and its contents.
- File does not exist (e.g. `missing.html`): return status 404.
- `redirect.html`: either return it as a normal page (it has a meta refresh and a
  link to `about.html`), or have the FixtureFetcher pretend it is a
  `301` to `http://fixture.test/about.html`. Pick one and document it.
- Optional: make the FixtureFetcher throw for a made-up `timeout.html` to test timeouts.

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

If you **keep** query strings, `/products/item1.html?ref=list` becomes a separate
URL at depth 2 (right after `item2.html`), even though it serves the same file.
That is a good thing to mention in your Canonical URL Policy write-up.

### With limits

- `maxDepth = 2`: pages 1–12 are fetched. `level3.html` is never enqueued.
- `maxPages = 5`: only pages 1–5 are fetched, in that order.
