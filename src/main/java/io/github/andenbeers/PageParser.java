package io.github.andenbeers;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PageParser {

    private PageParser() { }

    public static final int SUMMARY_LENGTH = 100;

    private static final Pattern TITLE = Pattern.compile(
            "<title[^>]*>([^<]*)(?:</title>)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern HIDDEN = Pattern.compile(
            "<!--.*?(?:-->|\\z)|<script\\b.*?(?:</script>|\\z)|<style\\b.*?(?:</style>|\\z)",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern TAG = Pattern.compile("<(?=[A-Za-z/!?])[^>]*>");

    public static String title(String html) {
        if (html == null) {
            return "";
        }
        Matcher m = TITLE.matcher(html);
        if (!m.find()) {
            return "";
        }
        return clean(m.group(1));
    }

    public static String summary(String html) {
        if (html == null) {
            return "";
        }
        String text = HIDDEN.matcher(html).replaceAll(" ");
        Matcher title = TITLE.matcher(text);
        text = title.replaceAll(" ");
        text = TAG.matcher(text).replaceAll(" ");
        text = clean(text);
        if (text.length() > SUMMARY_LENGTH) {
            int end = SUMMARY_LENGTH;
            if (Character.isHighSurrogate(text.charAt(end - 1))) {
                end--;
            }
            text = text.substring(0, end);
        }
        return text;
    }

    private static String clean(String text) {
        text = text.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&amp;", "&");
        return text.replaceAll("\\s+", " ").trim();
    }
}
