package io.github.andenbeers;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class FixtureFetcher implements Fetcher {

    private final Path root;

    public FixtureFetcher(Path root) {
        this.root = root;
    }

    @Override
    public FetchResult fetch(String url) throws IOException {
        String path = UrlNormalizer.cleanPath(URI.create(url).getPath());
        if (path.endsWith("/")) {
            path += "index.html";
        }

        Path file = root.resolve(path.substring(1));
        if (!Files.isRegularFile(file)) {
            return FetchResult.of(url, 404, "");
        }
        return FetchResult.of(url, 200, Files.readString(file, StandardCharsets.UTF_8));
    }
}
