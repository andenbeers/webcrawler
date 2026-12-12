# Demo video: quick guide

Target 4 to 5 minutes (the course suggests 3 to 7).

## Before you record

1. Open PowerShell in the project folder and run `mvn package` once.
2. Open `src/main/java/io/github/andenbeers/Crawler.java` in your editor.
3. Make the terminal and editor text large (Ctrl and `+`).
4. Close email, chat, and anything personal. Turn on Do Not Disturb.
5. Record with the Snipping Tool: Win+Shift+R, turn the microphone on, select the
   area, Start.

## Script

Run `cls` between steps.

### 1. Intro (20 seconds)

Show the repository page or the project folder.

Say: "This is my CS 2400 final project, number 15, a web crawler. It starts at a
page, follows the links breadth-first, and reports what it found."

### 2. Normal crawl from the documented command (90 seconds)

```powershell
java -cp target/classes io.github.andenbeers.Main --offline --depth 99 --pages 99 --out report.txt
```

```powershell
notepad report.txt
```

Point at, in order:

- SUMMARY: 17 discovered, 15 queued, 14 fetched, 2 skipped, 1 failed, 18 duplicates.
- One page entry: depth, status, title, summary, links.
- FAILED: the missing page, and the crawl kept going.
- SKIPPED: another domain, and a page blocked by `robots.txt`.
- DUPLICATES: the site has cycles, and each page was still fetched once.

Say that this runs on a sample site in `data/site`, so it is the same every time.

### 3. Boundary and invalid input (45 seconds)

```powershell
java -cp target/classes io.github.andenbeers.Main --offline --pages 5
```

Say: "With a limit of 5 pages, the rest are skipped with the reason page limit."

```powershell
java -cp target/classes io.github.andenbeers.Main --offline --pages 0
```

Say: "Zero pages is invalid, so it explains the problem and exits."

### 4. The data structures and algorithm (90 seconds)

In `Crawler.java`:

- Line 29, `frontier`: "A queue of pages found but not yet fetched. First in,
  first out is what makes this breadth-first."
- Line 77, the `while` loop: "Take the front page, fetch it, add its new links to
  the back."
- Line 236, `visit`: "A set of seen URLs stops repeats and cycles. Then it checks
  domain, robots, depth, and page limits."
- `graph`: "The links are stored as an adjacency list."

Say: "Time is linear in pages and links. Doubling the pages roughly doubled the
time." Show the table in `docs/COMPLEXITY.md`.

Say why not DFS: "Depth-first could reach a page first by a long path, so the
depth limit would depend on link order."

### 5. Tests (30 seconds)

```powershell
mvn test
```

Show the last lines: 187 tests, 0 failures, BUILD SUCCESS.

### 6. Close (20 seconds)

Name one limitation (one request at a time, no JavaScript) and one next step
(polite parallel crawling).

## Checklist

- [ ] Repository name and project shown
- [ ] Started from the documented command
- [ ] One full normal run
- [ ] One boundary or invalid input
- [ ] Central data structure and algorithm pointed out
- [ ] Tests passing
- [ ] No private information on screen

## After recording

Upload the video where your instructor can open it, put the link in
`demo/README.md`, and delete `report.txt`. Do not commit the video file.
