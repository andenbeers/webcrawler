# Core algorithms

## Breadth-first crawl (`Crawler.crawl`)

```text
crawl(seeds):
    normalize every seed; reject the call if one is not an http(s) URL
    clear all results
    for each seed:
        if robots.txt for this host is not loaded: load it
        if seed is new:
            mark it discovered
            if robots allows it: enqueue(seed, depth 0)
            else: record skipped "robots.txt"

    while frontier is not empty:
        url <- remove from the front of frontier
        process(url)

process(url):
    if url was already reached through a redirect: record duplicate; stop
    result <- fetch with retries
    if the fetch threw: record failed "error: ..."; stop
    if status is not 2xx: record failed "status N"; stop
    if the request was redirected:
        target <- normalize(final URL)
        if target is on another host or blocked by robots: record failed; stop
        if target was already fetched: record duplicate; stop
        remember target so it is not fetched again

    record url as fetched, with depth, status, title, and summary
    links <- extract and normalize the links in the body
    graph[url] <- links
    for each link: visit(link, depth of url + 1)

visit(link, depth):
    if link was seen before:        record duplicate
    else mark it discovered, then
        if host is not a seed host: skipped "other domain"
        else if robots blocks it:   skipped "robots.txt"
        else if depth > maxDepth:   skipped "depth limit"
        else if queued = maxPages:  skipped "page limit"
        else:                       enqueue(link, depth)

enqueue(url, depth):
    add url to queued; depth[url] <- depth; add url to the back of frontier
```

The frontier is first in, first out, so every page at depth `d` is processed
before any page at depth `d + 1`. The first time a page is seen is therefore
along a shortest path from a seed, and its depth is final.

The crawl ends because a URL enters the frontier only if it was never seen
before, and at most `maxPages` links are ever queued. A cycle just produces a
duplicate.

The loop is iterative. A depth-first version would be a stack (or recursion): it
could reach a page first by a long path, so a depth limit would give different
results depending on link order.

## Polite fetch with retries

```text
fetchWithRetries(url):
    for attempt = 1 to 3:
        wait until `delay` has passed since the previous request started
        try: result <- fetcher.fetch(url)
             if status is not 429, 500, 502, 503, or 504: return result
        on network error: if attempt = 3: rethrow
    return the last result
```

## robots.txt

```text
load(host):
    fetch /robots.txt
    if network error, 429, or 5xx: block the whole host ("robots.txt unavailable")
    else if not 2xx:               allow everything
    else: keep the Disallow prefixes of the "User-agent: *" group

allows(path):
    return no prefix is a start of path
```

## URL normalization

```text
normalize(url):
    parse; return nothing if malformed, not http or https, or has no host
    lowercase the scheme and host
    drop the port if it is the default (80 for http, 443 for https)
    split the path on "/"; push names on a stack, ".." pops, "." is ignored
    drop the query and the fragment
    return scheme://host[:port]/path

resolve(page, href):
    if href is empty, "#...", or "?...": return normalize(page)
    return normalize(href resolved against page)
```

## Link extraction

```text
extract(html, page):
    for each href attribute inside an <a> tag, in order:
        url <- resolve(page, value)
        if url exists: add it to the list
    return the list, repeats included
```
