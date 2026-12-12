# Example session

Every command is run from the project root after `mvn package`. All of them use
the synthetic site in `data/site`, so the output is the same on every run and no
network is needed. The blocks below are copied from real runs.

## 1. Full crawl

```bash
java -cp target/classes io.github.andenbeers.Main --offline --depth 99 --pages 99 --out report.txt
```

The command prints nothing and writes `report.txt`, which matches
`data/sample-report.txt`. To check in PowerShell (no output means they match):

```powershell
Compare-Object (Get-Content report.txt) (Get-Content data/sample-report.txt)
```

In bash:

```bash
diff --strip-trailing-cr report.txt data/sample-report.txt
```

Summary and the first two pages:

```text
CRAWL REPORT

SUMMARY
discovered: 17
queued: 15
fetched: 14
skipped: 2
failed: 1
duplicate links: 18 (7 distinct URLs)

PAGES (in fetch order)

1. http://fixture.test/index.html
   depth: 0
   status: 200
   title: Fixture Home
   summary: Welcome to the Fixture Site This is the seed page for the crawler tests. It links to every section o
   links (8):
     http://fixture.test/about.html
     http://fixture.test/products/list.html
     http://fixture.test/blog/post1.html
     http://fixture.test/about.html
     https://www.example.org/
     http://fixture.test/missing.html
     http://fixture.test/redirect.html
     http://fixture.test/deep/level1.html

2. http://fixture.test/about.html
   depth: 1
   status: 200
   title: About Us
   summary: About Us We are a small made-up company that exists only to test web crawlers. Team Alice, Bob, and 
   links (4):
     http://fixture.test/index.html
     http://fixture.test/contact.html
     http://fixture.test/about.html
     http://fixture.test/index.html

```

What was not fetched, and why:

```text
FAILED
http://fixture.test/missing.html  status 404

SKIPPED
https://www.example.org/  reason: other domain
http://fixture.test/private/secret.html  reason: robots.txt

DUPLICATES
http://fixture.test/about.html  seen again 5 times
http://fixture.test/index.html  seen again 5 times
http://fixture.test/products/item1.html  seen again 2 times
http://fixture.test/products/item2.html  seen again 1 times
http://fixture.test/products/list.html  seen again 1 times
http://fixture.test/blog/post1.html  seen again 1 times
http://fixture.test/blog/post2.html  seen again 3 times
```

## 2. Depth limit

```bash
java -cp target/classes io.github.andenbeers.Main --offline --depth 1
```

Summary and skipped links (the page list is left out here):

```text
CRAWL REPORT

SUMMARY
discovered: 13
queued: 7
fetched: 6
skipped: 6
failed: 1
duplicate links: 9 (3 distinct URLs)

SKIPPED
https://www.example.org/  reason: other domain
http://fixture.test/contact.html  reason: depth limit
http://fixture.test/products/item1.html  reason: depth limit
http://fixture.test/products/item2.html  reason: depth limit
http://fixture.test/blog/post2.html  reason: depth limit
http://fixture.test/deep/level2.html  reason: depth limit

```

## 3. Missing page

```bash
java -cp target/classes io.github.andenbeers.Main --offline http://fixture.test/missing.html
```

```text
CRAWL REPORT

SUMMARY
discovered: 1
queued: 1
fetched: 0
skipped: 0
failed: 1
duplicate links: 0 (0 distinct URLs)

PAGES (in fetch order)

FAILED
http://fixture.test/missing.html  status 404

SKIPPED

DUPLICATES
```

## 4. Invalid input

```bash
java -cp target/classes io.github.andenbeers.Main --offline --pages 0
```

```text
Error: --pages must be between 1 and 2147483647: 0
Usage: Main [--depth N] [--pages N] [--delay MS] [--offline] [--out FILE] [seed urls...]
```

The exit code is 2.
