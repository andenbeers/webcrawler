package io.github.andenbeers;

public final class FetchResult {

    private final String requestedUrl;
    private final String finalUrl;
    private final int status;
    private final String body;

    public FetchResult(String requestedUrl, String finalUrl, int status, String body) {
        this.requestedUrl = requestedUrl;
        this.finalUrl = finalUrl;
        this.status = status;
        this.body = body;
    }

    public static FetchResult of(String url, int status, String body) {
        return new FetchResult(url, url, status, body);
    }

    public String requestedUrl() {
        return requestedUrl;
    }

    public String finalUrl() {
        return finalUrl;
    }

    public int status() {
        return status;
    }

    public String body() {
        return body;
    }

    public boolean isSuccess() {
        return status >= 200 && status < 300;
    }

    public boolean isRedirected() {
        return !requestedUrl.equals(finalUrl);
    }
}
