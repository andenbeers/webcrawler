package io.github.andenbeers;

import java.io.IOException;

public interface Fetcher {

    FetchResult fetch(String url) throws IOException, InterruptedException;
}
