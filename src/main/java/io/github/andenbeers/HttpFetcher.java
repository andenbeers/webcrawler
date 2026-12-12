package io.github.andenbeers;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class HttpFetcher implements Fetcher {

    public static final String DEFAULT_USER_AGENT = "WebCrawlerClassProject/1.0";
    public static final long DEFAULT_MAX_BODY_BYTES = 5_000_000;

    private static final Pattern CHARSET = Pattern.compile(
            "charset\\s*=\\s*\"?([^\";\\s]+)", Pattern.CASE_INSENSITIVE);

    private final HttpClient client;
    private final String userAgent;
    private final Duration requestTimeout;
    private final long maxBodyBytes;

    public HttpFetcher() {
        this(DEFAULT_USER_AGENT, Duration.ofSeconds(5), Duration.ofSeconds(10));
    }

    public HttpFetcher(String userAgent, Duration connectTimeout, Duration requestTimeout) {
        this(userAgent, connectTimeout, requestTimeout, DEFAULT_MAX_BODY_BYTES);
    }

    public HttpFetcher(String userAgent, Duration connectTimeout, Duration requestTimeout, long maxBodyBytes) {
        if (userAgent == null || userAgent.isBlank()) {
            throw new IllegalArgumentException("User agent is required");
        }
        requirePositive(connectTimeout, "Connect timeout");
        requirePositive(requestTimeout, "Request timeout");
        if (maxBodyBytes < 1) {
            throw new IllegalArgumentException("Body limit must be positive");
        }
        this.userAgent = userAgent;
        this.requestTimeout = requestTimeout;
        this.maxBodyBytes = maxBodyBytes;
        this.client = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    private static void requirePositive(Duration duration, String name) {
        if (duration == null || duration.isZero() || duration.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    @Override
    public FetchResult fetch(String url) throws IOException, InterruptedException {
        HttpRequest request = request(url);
        CompletableFuture<HttpResponse<byte[]>> future = client.sendAsync(request, info -> {
            if (isText(info.headers().firstValue("Content-Type").orElse(""))) {
                return new LimitedBody(maxBodyBytes);
            }
            return HttpResponse.BodySubscribers.replacing(new byte[0]);
        });

        HttpResponse<byte[]> response;
        try {
            response = future.get(requestTimeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new HttpTimeoutException("Timed out: " + url);
        } catch (InterruptedException e) {
            future.cancel(true);
            throw e;
        } catch (ExecutionException e) {
            if (e.getCause() instanceof IOException cause) {
                throw cause;
            }
            throw new IOException("Request failed: " + url, e.getCause());
        }

        Charset charset = charsetOf(response.headers().firstValue("Content-Type").orElse(""));
        return new FetchResult(url, response.uri().toString(), response.statusCode(),
                new String(response.body(), charset));
    }

    private HttpRequest request(String url) throws IOException {
        if (url == null) {
            throw new IOException("Malformed URL: null");
        }
        try {
            return HttpRequest.newBuilder(URI.create(url))
                    .timeout(requestTimeout)
                    .header("User-Agent", userAgent)
                    .GET()
                    .build();
        } catch (IllegalArgumentException e) {
            throw new IOException("Malformed URL: " + url, e);
        }
    }

    static boolean isText(String contentType) {
        String type = contentType.toLowerCase(Locale.ROOT);
        return type.isEmpty() || type.startsWith("text/") || type.contains("html") || type.contains("xml");
    }

    static Charset charsetOf(String contentType) {
        Matcher m = CHARSET.matcher(contentType);
        if (!m.find()) {
            return StandardCharsets.UTF_8;
        }
        try {
            return Charset.forName(m.group(1));
        } catch (IllegalArgumentException e) {
            return StandardCharsets.UTF_8;
        }
    }

    private static final class LimitedBody implements HttpResponse.BodySubscriber<byte[]> {

        private final CompletableFuture<byte[]> result = new CompletableFuture<>();
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private final long limit;
        private Flow.Subscription subscription;

        LimitedBody(long limit) {
            this.limit = limit;
        }

        @Override
        public CompletionStage<byte[]> getBody() {
            return result;
        }

        @Override
        public void onSubscribe(Flow.Subscription s) {
            subscription = s;
            s.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(List<ByteBuffer> buffers) {
            for (ByteBuffer buffer : buffers) {
                if (result.isDone()) {
                    return;
                }
                if (bytes.size() + (long) buffer.remaining() > limit) {
                    subscription.cancel();
                    result.completeExceptionally(new IOException("Response larger than " + limit + " bytes"));
                    return;
                }
                byte[] chunk = new byte[buffer.remaining()];
                buffer.get(chunk);
                bytes.write(chunk, 0, chunk.length);
            }
        }

        @Override
        public void onError(Throwable error) {
            result.completeExceptionally(error);
        }

        @Override
        public void onComplete() {
            result.complete(bytes.toByteArray());
        }
    }
}
