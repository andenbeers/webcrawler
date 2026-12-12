# Complexity analysis

## Variables

| Symbol | Meaning |
|---|---|
| `V` | pages fetched |
| `E` | links extracted, repeats included |
| `L` | length of one page |
| `u` | length of one URL |
| `R` | length of one `robots.txt` |
| `d` | number of `Disallow` rules |
| `H` | number of seed hosts |

Hash set and map operations are expected O(1) once the key is hashed, which costs
O(u).

## Each operation

| Operation | Time | Extra space |
|---|---|---|
| Normalize or resolve a URL | O(u) | O(u) |
| Extract links from a page | O(L) on normal HTML, O(L²) worst case | O(links × u) |
| Title and summary | O(L) | O(L) |
| Visited check and insert | O(u) expected | O(u) per new URL |
| Enqueue, dequeue | O(1) amortized | O(1) |
| Domain check | O(u) | none |
| Parse `robots.txt` | O(R) | O(R) |
| Robots check for a URL | O(d × u) | none |
| Depth and page limit check | O(1) | none |
| Count a duplicate, record a skip or failure | O(u) | O(u) per distinct URL |
| Add a page to the graph | O(links) | O(links) |
| Fetch (offline) | O(L) | O(L) |
| Fetch (network) | dominated by latency; at most 3 attempts | O(L), capped at 5 MB |
| Build the report | O((V + E) × u) | O((V + E) × u) |

The worst case for extraction is a page with many `<a` openings and no closing
`>`, where the pattern rescans the rest of the page each time. The 5 MB body limit
bounds the damage.

## Whole crawl

Time: **O(V × L + E × d × u)**. With short URLs and few robots rules this is
O(V × L + E): reading the pages plus one constant-time step per link. It is the
usual O(V + E) of breadth-first search, with the cost of parsing each vertex
included.

Space: **O((V + E) × u + L)**. Only one page body is held at a time. The visited
set, graph, and result lists grow with the site. `maxPages` limits `V`, but not
the number of skipped links that are remembered.

With a delay `D`, a crawl that makes `n` requests takes at least (n − 1) × D. At
the default of one second, waiting is far larger than computing.

## Operation counts

`ScalingTest` builds a site where each of `V` pages has 6 links, and checks these
exact counts:

| V | Requests (V + 1) | Links extracted (6V) | Queued (V) | Duplicates (5V + 1) |
|---|---|---|---|---|
| 100 | 101 | 600 | 100 | 501 |
| 200 | 201 | 1200 | 200 | 1001 |
| 400 | 401 | 2400 | 400 | 2001 |

Every count doubles with `V`. On the sample site: 14 pages fetched, 34 links
extracted, 15 queued, 18 duplicates, and 16 requests (`robots.txt`, 14 pages, and
one 404).

## Doubling experiment

Method: generated pages served from memory, delay 0, time for one crawl plus
report, median of 7 runs after 20 warm-up runs.
Machine: AMD Ryzen 7 9700X, 32 GB RAM, Windows 11, JDK 21.
Measured 2026-12-11.

Doubling the number of pages (about 2,000 characters each, 6 links each):

| Pages | Links | Time (ms) | Ratio |
|---|---|---|---|
| 1,000 | 6,000 | 44.2 | |
| 2,000 | 12,000 | 91.0 | 2.06 |
| 4,000 | 24,000 | 184.8 | 2.03 |
| 8,000 | 48,000 | 364.9 | 1.98 |
| 16,000 | 96,000 | 746.7 | 2.05 |
| 32,000 | 192,000 | 1471.5 | 1.97 |

Doubling the page size (2,000 pages, 6 links each):

| Characters per page | Time (ms) | Ratio |
|---|---|---|
| 2,000 | 90.7 | |
| 4,000 | 169.7 | 1.87 |
| 8,000 | 326.3 | 1.92 |
| 16,000 | 636.8 | 1.95 |
| 32,000 | 1269.3 | 1.99 |

Both ratios stay close to 2, which matches linear growth in `V` and in `L`.

To repeat it, from the project root:

```powershell
mvn test-compile
```

```powershell
java -cp "target/classes;target/test-classes" io.github.andenbeers.DoublingExperiment
```

On macOS or Linux use `:` in place of `;` in the classpath.

## Scalability limits

- One request at a time: at the default delay, 10,000 pages take about 2.8 hours.
- All results stay in memory and are lost if the program stops.
- One global delay makes a crawl of several hosts slower than it needs to be.
- Polite parallel crawling would need one delay per host and a thread-safe
  visited set.
