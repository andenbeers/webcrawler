# Test plan

## Approach

- JUnit 5, run with `mvn test`.
- No test uses the public internet. Pages come from `data/site`, from an
  in-memory fake fetcher, or from a server on `127.0.0.1`.
- The full crawl of the sample site is compared with `data/sample-report.txt`.

## Categories and representative cases

| Category | Case | Expected behavior |
|---|---|---|
| Normal | Full crawl of the sample site | 14 pages in breadth-first order, report equals the saved one |
| Normal | Relative link `../about.html` | Resolved and normalized |
| Cycle | `index` and `about` link to each other; `about` links to itself | Each page fetched once, repeats counted as duplicates |
| Duplicate | Fragment-only link, uppercase host with `:80` | No second visit |
| Boundary | `--depth 0` | Only the seed is fetched |
| Boundary | `--pages 5` | Five URLs queued, the rest skipped "page limit" |
| Boundary | Summary longer than 100 characters, emoji at the cut | Cut at 100 without splitting the character |
| Boundary | Response over the size limit | Error, not out of memory |
| Invalid input | `--pages 0`, `--depth abc`, unknown option, `mailto:` seed | Message and usage, exit code 2 |
| Invalid input | Malformed link on a page | That link is ignored, the others are kept |
| Invalid input | Broken `robots.txt` lines, bad text encoding, malformed HTML | No crash |
| Failure | Missing page | Recorded as failed with status 404, crawl continues |
| Failure | Timeout, refused connection | Retried, then recorded; crawl continues |
| Failure | 429, 500, 502, 503, 504 | Tried three times |
| Failure | `robots.txt` returns 500 or cannot be reached | Host is not crawled |
| Policy | Link to another domain | Skipped, never requested |
| Policy | `/private/secret.html` disallowed | Skipped, never requested |
| Policy | Redirect to another domain or a blocked path | Not parsed |
| Politeness | Delay between requests, including retries | Gap at least the delay |
| Determinism | Same crawl twice | Identical reports |
| Scaling | 100, 200, 400 pages | Operation counts grow linearly |

## Where the tests are

| Test class | Tests | Covers |
|---|---|---|
| `UrlNormalizerTest` | 43 | canonical URLs, relative links, unusable input |
| `LinkExtractorTest` | 12 | quoting styles, order, bad links |
| `RobotsRulesTest` | 9 | groups, prefixes, comments |
| `PageParserTest` | 8 | titles, summaries, hidden content |
| `FetchResultTest` | 10 | validation, success range |
| `FixtureFetcherTest` | 14 | files, 404, path traversal |
| `HttpFetcherTest` | 11 | status, redirects, timeouts, size, charset |
| `CrawlerTest` | 15 | order, limits, counts, categories |
| `CrawlerFailureTest` | 26 | errors, retries, robots failures, redirects |
| `RateLimitTest` | 6 | delay and interruption |
| `ScalingTest` | 3 | operation counts |
| `ReportTest` | 7 | report contents |
| `MainTest` | 23 | options, exit codes, live mode on loopback |
| **Total** | **187** | |

Parameterized tests are counted once per input.

## Record of execution

| Date | Command | Environment | Result |
|---|---|---|---|
| 2026-12-11 | `mvn test` | Windows 11, JDK 21.0.8, Maven 3.10.0 | 187 run, 0 failures, 0 errors, 0 skipped |

The build targets Java 17.

## Not covered

- Real public websites and HTTPS certificates, on purpose.
- macOS and Linux have not been run. One test (`--out` to a read-only file) skips
  itself where the file cannot be made read-only.
- Timing tests allow a few milliseconds of timer error and could be affected by a
  very busy machine.
