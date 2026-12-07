package io.github.andenbeers;

public final class PageInfo {

    private final String url;
    private final int depth;
    private final int status;
    private final String title;
    private final String summary;

    public PageInfo(String url, int depth, int status, String title, String summary) {
        this.url = url;
        this.depth = depth;
        this.status = status;
        this.title = title;
        this.summary = summary;
    }

    public String url() {
        return url;
    }

    public int depth() {
        return depth;
    }

    public int status() {
        return status;
    }

    public String title() {
        return title;
    }

    public String summary() {
        return summary;
    }
}
