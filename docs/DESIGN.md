# Design

Pseudocode for the algorithms is in [ALGORITHMS.md](ALGORITHMS.md).

## Architecture

```mermaid
flowchart TD
    Main["Main (command line)"] --> Crawler
    Main --> Report
    Report --> Crawler
    Crawler --> Fetcher["Fetcher (interface)"]
    Fetcher --> HttpFetcher["HttpFetcher (network)"]
    Fetcher --> FixtureFetcher["FixtureFetcher (data/site)"]
    Crawler --> RobotsRules
    Crawler --> LinkExtractor
    Crawler --> PageParser
    LinkExtractor --> UrlNormalizer
    Crawler --> UrlNormalizer
```

The crawler only knows the `Fetcher` interface. That keeps network code out of the
algorithm, and lets tests replace the web with files or in-memory pages.

## Flow of one URL

```mermaid
flowchart LR
    A[Frontier] --> B[Fetch]
    B --> C[Parse title and summary]
    B --> D[Extract and normalize links]
    D --> E{Seen before?}
    E -- yes --> F[Duplicate]
    E -- no --> G{Host, robots, depth, pages OK?}
    G -- no --> H[Skipped with reason]
    G -- yes --> A
```

## Data model

| Class | Holds |
|---|---|
| `FetchResult` | requested URL, final URL, status, body |
| `PageInfo` | URL, depth, status, title, summary (at most 100 characters) |
| `RobotsRules` | list of disallowed path prefixes for one host |
| `Crawler` | the collections below |

## Central data structures

| Field | Type | Purpose | Why this structure |
|---|---|---|---|
| `frontier` | `Queue` (`ArrayDeque`) | URLs waiting to be fetched | FIFO order is what makes the search breadth-first; O(1) at both ends; no node objects as in a linked list |
| `discovered` | `LinkedHashSet` | every canonical URL ever seen (the visited set) | O(1) expected membership test, which runs once per link; keeps insertion order |
| `queued` | `LinkedHashSet` | URLs ever put in the frontier | its size enforces `maxPages` in O(1) |
| `fetched` | `ArrayList` | successful pages in fetch order | only appended and read in order |
| `failed`, `skipped` | `LinkedHashMap` URL to reason | what was not loaded, and why | one entry per URL, ordered, so reports are identical between runs |
| `duplicates` | `LinkedHashMap` URL to count | repeat sightings | `merge` counts in O(1) |
| `depths` | `HashMap` | URL to depth | lookup only; order is not needed |
| `graph` | `LinkedHashMap` URL to list of URLs | the site as an adjacency list | the web is sparse, so V + E space beats a V by V matrix |
| `pages` | `LinkedHashMap` URL to `PageInfo` | page data for the report | lookup by URL, printed in fetch order |
| `robots` | `HashMap` host to rules | one `robots.txt` per seed host; its keys are also the allowed hosts | O(1) domain check |

A priority queue was considered for the frontier. It would help if some pages
mattered more than others, but it costs O(log n) per operation and loses the
plain level-by-level order.

## Invariants

1. A URL is stored only in canonical form.
2. A URL enters the frontier at most once.
3. Every discovered URL is either queued or skipped, never both.
4. When a crawl finishes, every queued URL was fetched, failed, or recorded as a
   duplicate because a redirect led to a page already covered.
5. The frontier holds URLs in non-decreasing depth order.
6. No queued link has depth greater than `maxDepth`.
7. Links never push `queued` past `maxPages`. Seeds are exempt from both limits.
8. `graph` and `pages` have exactly one entry per fetched page.
9. Two requests never start closer together than the delay.

## Policies

**Canonical URL.** Lowercase scheme and host, default port removed, fragment and
query removed, `.` and `..` collapsed. A trailing slash is kept, because
`/a` and `/a/` can be different pages.

**Same domain.** Only hosts that appear in the seeds. Port and scheme are ignored.

**Depth and page limits.** Checked before a URL is queued. A failed page still
uses one of the `maxPages` slots.

**Redirects.** A redirect uses the original URL's slot. The final URL is
normalized and checked against the domain and robots rules before its content is
used. Links are resolved against the final URL, and the target is not fetched a
second time.

**Failures.** One bad page never stops the crawl. Temporary statuses and network
errors are tried three times. If `robots.txt` cannot be read because of a network
error, 429, or 5xx, the host is not crawled.

**Network safety.** `robots.txt`, user agent `WebCrawlerClassProject/1.0`, one
request at a time with a delay, a 5 second connect timeout, a 10 second request
timeout, a 5 MB body limit, non-text bodies discarded, and an offline mode.
