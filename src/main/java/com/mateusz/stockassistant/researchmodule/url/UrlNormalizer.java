package com.mateusz.stockassistant.researchmodule.url;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Produces {@code normalized_url}, used for duplicate detection:
 * lower-case scheme and host, no {@code www.}, no fragment, no trailing {@code /},
 * no tracking parameters, remaining query parameters sorted.
 * A URL without a scheme (Telegram detects bare {@code example.com/x}) gets {@code https://}.
 */
@Component
public class UrlNormalizer {

    private static final Set<String> TRACKING_PARAMS = Set.of(
            "fbclid", "gclid", "igshid", "si", "mibextid", "ref", "ref_src", "share_id");

    public String normalize(String rawUrl) {
        if (rawUrl == null) {
            throw new IllegalArgumentException("URL must not be null");
        }
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("URL must not be empty");
        }

        String urlWithScheme = withScheme(trimmed);
        URI uri;
        try {
            uri = new URI(urlWithScheme);
        } catch (URISyntaxException e) {
            // Can't be parsed: fall back to the trimmed text, so exact resends are still detected
            return trimmed;
        }
        if (uri.getRawAuthority() == null) {
            return trimmed;
        }

        String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        sb.append(scheme).append("://");

        String host = uri.getHost() != null ? uri.getHost() : uri.getRawAuthority();
        host = host.toLowerCase(Locale.ROOT);
        if (host.startsWith("www.")) {
            host = host.substring(4);
        }
        sb.append(host);
        if (uri.getHost() != null && uri.getPort() != -1) {
            sb.append(':').append(uri.getPort());
        }

        String path = uri.getRawPath() == null ? "" : uri.getRawPath();
        while (path.endsWith("/")) {
            int lastIndex = path.length() - 1;
            path = path.substring(0, lastIndex);
        }
        sb.append(path);

        String rawQuery = uri.getRawQuery();
        String query = normalizeQuery(rawQuery);
        if (!query.isEmpty()) {
            sb.append('?').append(query);
        }
        return sb.toString();
    }

    private static String withScheme(String url) {
        return url.matches("(?i)^[a-z][a-z0-9+.\\-]*://.*") ? url : "https://" + url;
    }

    private static String normalizeQuery(String rawQuery) {
        if (rawQuery == null || rawQuery.isEmpty()) {
            return "";
        }
        List<String[]> params = new ArrayList<>();
        for (String pair : rawQuery.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int eq = pair.indexOf('=');
            String name = eq >= 0 ? pair.substring(0, eq) : pair;
            if (name.isEmpty() || isTrackingParam(name)) {
                continue;
            }
            params.add(new String[]{name, pair});
        }
        Comparator<String[]> byNameThenPair = Comparator.<String[], String>comparing(p -> p[0]).thenComparing(p -> p[1]);
        params.sort(byNameThenPair);
        List<String> sortedPairs = params.stream().map(p -> p[1]).toList();
        return String.join("&", sortedPairs);
    }

    private static boolean isTrackingParam(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.startsWith("utm_") || TRACKING_PARAMS.contains(lower);
    }
}
