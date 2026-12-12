# Web Crawler

CS 2400 final project #15.

Demo: https://www.youtube.com/watch?v=WKwoBuTIHls

## Problem

A website is a directed graph: pages are nodes and links are edges. This program
starts at one or more URLs, visits the pages of that site breadth-first, follows
the site's rules, and writes a report of what it found: every page with its
title, summary, and links, plus everything it skipped or could not load, and why.

It is meant for someone who wants a map of a small site or wants to find its
broken links. It is not a search engine and it does not run JavaScript.

## Features

- Breadth-first crawl with a queue and a visited set.
- URL normalization, so different spellings of one page are visited once.
- Limits: maximum depth, maximum page count, same domain only.
- `robots.txt`, a descriptive user agent (`WebCrawlerClassProject/1.0`), and a
  delay between requests.
- Retries, timeouts, redirects, and missing pages are reported without stopping
  the crawl.
- Offline mode that crawls the sample site in `data/site` with no network.
- Plain-text report to the screen or to a file.

## Requirements

- JDK 17 or newer
- Apache Maven 3.8 or newer
- Internet access the first time, so Maven can download JUnit and its plugins

Check what you have:

```bash
java -version
mvn -version
```

## Setup from a clean clone

```bash
git clone https://github.com/andenbeers/webcrawler.git
cd webcrawler
mvn test
mvn package
```

There are no environment variables, keys, or config files. Run every command
below from the project root, because offline mode reads the folder `data/site`.

## Run

Offline, on the sample site (no network, no delay):

```bash
java -cp target/classes io.github.andenbeers.Main --offline --depth 99 --pages 99
```

Save the report to a file:

```bash
java -cp target/classes io.github.andenbeers.Main --offline --depth 99 --pages 99 --out report.txt
```

A real website (only crawl sites you are allowed to):

```bash
java -cp target/classes io.github.andenbeers.Main --depth 1 --pages 10 https://example.com/
```

| Option | Meaning | Default |
|---|---|---|
| `--depth N` | Furthest link distance from a seed, 0 or more | 3 |
| `--pages N` | Most URLs to queue, 1 or more | 50 |
| `--delay MS` | Milliseconds between requests | 1000 online, 0 offline |
| `--offline` | Crawl `data/site`; the seed defaults to `http://fixture.test/index.html` | off |
| `--out FILE` | Write the report to a file | screen |

Any other argument is a seed URL. Exit codes: 0 finished, 1 the report could not
be written or the crawl was stopped, 2 bad arguments.

## Test

```bash
mvn test
```

187 JUnit tests. They use the files in `data/`, in-memory fake pages, and a
server on `127.0.0.1`. None of them touch the internet. See
[docs/TEST_PLAN.md](docs/TEST_PLAN.md).

## Sample output

The top of the full offline crawl:

```text
CRAWL REPORT

SUMMARY
discovered: 17
queued: 15
fetched: 14
skipped: 2
failed: 1
duplicate links: 18 (7 distinct URLs)
```

The complete output is in [data/sample-report.txt](data/sample-report.txt), and a
walk-through with more runs is in
[docs/EXAMPLE_SESSION.md](docs/EXAMPLE_SESSION.md).

## Project layout

| Path | Contents |
|---|---|
| `src/main/java/` | The crawler |
| `src/test/java/` | Tests and the timing experiment |
| `data/` | Synthetic sample site and its expected report |
| `docs/` | Design, algorithms, complexity, test plan, AI disclosure |
| `demo/` | Demo video link or screenshots |

## Documents

- [Design](docs/DESIGN.md)
- [Core algorithms in pseudocode](docs/ALGORITHMS.md)
- [Complexity analysis](docs/COMPLEXITY.md)
- [Test plan](docs/TEST_PLAN.md)
- [Example session](docs/EXAMPLE_SESSION.md)
- [AI use disclosure](docs/AI_DISCLOSURE.md)

## Limitations

- HTML and `robots.txt` are read with simple patterns, not full parsers. Links in
  comments or scripts are followed, and `<base href>` is ignored.
- `robots.txt`: only `Disallow` in the `User-agent: *` group is used. `Allow`,
  `Crawl-delay`, and wildcards are ignored.
- "Same domain" means the same host name as a seed. Subdomains count as other
  domains.
- Query strings are removed, so pages that differ only by query are one page.
- One request at a time, with one delay shared by all hosts.
- Everything is held in memory, and nothing is saved between runs.
- No JavaScript, so links created by scripts are not seen.

## Team

- Anden Beers
