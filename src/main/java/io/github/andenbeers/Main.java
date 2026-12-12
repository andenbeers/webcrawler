package io.github.andenbeers;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Main {

    static final String USAGE = "Usage: Main [--depth N] [--pages N] [--delay MS] [--offline] [--out FILE] [seed urls...]";

    private static final Path FIXTURE_ROOT = Path.of("data/site");

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        return run(args, out, err, FIXTURE_ROOT);
    }

    static int run(String[] args, PrintStream out, PrintStream err, Path fixtureRoot) {
        Options options;
        Fetcher fetcher;
        try {
            options = Options.parse(args);
            fetcher = options.offline ? new FixtureFetcher(fixtureRoot) : new HttpFetcher();
        } catch (IllegalArgumentException e) {
            err.println("Error: " + e.getMessage());
            err.println(USAGE);
            return 2;
        }

        Crawler crawler = new Crawler(fetcher, options.maxDepth, options.maxPages, options.delayMillis);
        try {
            crawler.crawl(options.seeds);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            err.println("Error: crawl interrupted");
            return 1;
        } catch (RuntimeException e) {
            err.println("Error: crawl failed: " + e);
            return 1;
        }

        return write(Report.build(crawler), options.outFile, out, err);
    }

    private static int write(String report, Path outFile, PrintStream out, PrintStream err) {
        if (outFile == null) {
            out.print(report);
            out.flush();
            return 0;
        }
        try {
            Files.writeString(outFile, report);
            return 0;
        } catch (IOException e) {
            err.println("Error: could not write " + outFile + " (" + e.getClass().getSimpleName() + ")");
            out.print(report);
            out.flush();
            return 1;
        }
    }

    private static final class Options {

        private final List<String> seeds = new ArrayList<>();
        private int maxDepth = 3;
        private int maxPages = 50;
        private long delayMillis;
        private boolean offline;
        private Path outFile;

        static Options parse(String[] args) {
            Options options = new Options();
            Long delay = null;
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                switch (arg) {
                    case "--depth" -> options.maxDepth = (int) number(arg, value(args, i++), 0, Integer.MAX_VALUE);
                    case "--pages" -> options.maxPages = (int) number(arg, value(args, i++), 1, Integer.MAX_VALUE);
                    case "--delay" -> delay = number(arg, value(args, i++), 0, Long.MAX_VALUE);
                    case "--out" -> options.outFile = outFile(value(args, i++));
                    case "--offline" -> options.offline = true;
                    default -> options.seeds.add(seed(arg));
                }
            }
            options.delayMillis = delay != null ? delay : options.offline ? 0 : 1000;
            if (options.seeds.isEmpty()) {
                if (!options.offline) {
                    throw new IllegalArgumentException("Give at least one seed URL, or use --offline");
                }
                options.seeds.add("http://" + FixtureFetcher.HOST + "/index.html");
            }
            return options;
        }

        private static String value(String[] args, int i) {
            if (i + 1 >= args.length || args[i + 1].startsWith("--")) {
                throw new IllegalArgumentException(args[i] + " needs a value");
            }
            return args[i + 1];
        }

        private static long number(String name, String text, long min, long max) {
            long number;
            try {
                number = Long.parseLong(text);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(name + " must be a whole number: " + text);
            }
            if (number < min || number > max) {
                throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ": " + text);
            }
            return number;
        }

        private static Path outFile(String text) {
            Path path = Path.of(text);
            if (Files.isDirectory(path)) {
                throw new IllegalArgumentException("--out is a folder: " + text);
            }
            Path parent = path.toAbsolutePath().getParent();
            if (parent == null || !Files.isDirectory(parent)) {
                throw new IllegalArgumentException("--out folder does not exist: " + text);
            }
            return path;
        }

        private static String seed(String arg) {
            if (arg.startsWith("-")) {
                throw new IllegalArgumentException("Unknown option: " + arg);
            }
            if (UrlNormalizer.normalize(arg) == null) {
                throw new IllegalArgumentException("Not a valid http(s) URL: " + arg);
            }
            return arg;
        }
    }
}
