package io.github.andenbeers;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class HttpFetcher implements Fetcher {

    public static final String DEFAULT_USER_AGENT = "WebCrawlerClassProject/1.0";

    private final HttpClient client;
    private final String userAgent;
    private final Duration requestTimeout;

    public HttpFetcher() {
        this(DEFAULT_USER_AGENT, Duration.ofSeconds(5), Duration.ofSeconds(10));
    }

    public HttpFetcher(String userAgent, Duration connectTimeout, Duration requestTimeout) {
        this.userAgent = userAgent;
        this.requestTimeout = requestTimeout;
        this.client = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @Override
    public FetchResult fetch(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(requestTimeout)
                .header("User-Agent", userAgent)
                .GET()
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        return new FetchResult(url, response.uri().toString(), response.statusCode(), response.body());
    }
}
