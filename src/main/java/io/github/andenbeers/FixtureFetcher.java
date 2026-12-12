package io.github.andenbeers;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

public final class FixtureFetcher implements Fetcher {

    public static final String HOST = "fixture.test";

    private final Path root;

    public FixtureFetcher(Path root) {
        if (root == null || !Files.isDirectory(root)) {
            throw new IllegalArgumentException("Fixture folder not found (run from the project root): " + root);
        }
        this.root = root.toAbsolutePath().normalize();
    }

    @Override
    public FetchResult fetch(String url) throws IOException {
        URI uri = parse(url);
        if (!HOST.equalsIgnoreCase(uri.getHost())) {
            return FetchResult.of(url, 404, "");
        }

        String path = UrlNormalizer.cleanPath(uri.getPath());
        if (path.endsWith("/")) {
            path += "index.html";
        }

        Path file;
        try {
            file = root.resolve(path.substring(1)).normalize();
        } catch (InvalidPathException e) {
            return FetchResult.of(url, 404, "");
        }
        if (!file.startsWith(root) || !Files.isRegularFile(file)
                || !file.toRealPath().startsWith(root.toRealPath())) {
            return FetchResult.of(url, 404, "");
        }
        return FetchResult.of(url, 200, new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
    }

    private static URI parse(String url) throws IOException {
        if (url == null) {
            throw new IOException("Malformed URL: null");
        }
        try {
            return new URI(url);
        } catch (URISyntaxException e) {
            throw new IOException("Malformed URL: " + url, e);
        }
    }
}
