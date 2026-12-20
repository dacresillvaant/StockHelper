package com.mateusz.stockassistant.researchmodule.url;

import com.mateusz.stockassistant.researchmodule.domain.ResearchSource;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Derives the {@link ResearchSource} from the URL host. Anything unknown or unparsable is {@link ResearchSource#WEB}.
 */
@Component
public class SourceDetector {

    private static final List<String> FACEBOOK_DOMAINS = List.of("facebook.com", "fb.com", "fb.watch", "fb.me");
    private static final List<String> REDDIT_DOMAINS = List.of("reddit.com", "redd.it");
    private static final List<String> YOUTUBE_DOMAINS = List.of("youtube.com", "youtu.be", "youtube-nocookie.com");

    private static final Map<ResearchSource, List<String>> DOMAINS = Map.of(
            ResearchSource.FACEBOOK, FACEBOOK_DOMAINS,
            ResearchSource.REDDIT, REDDIT_DOMAINS,
            ResearchSource.YOUTUBE, YOUTUBE_DOMAINS);

    public ResearchSource detect(String url) {
        String host = extractHost(url);
        if (host == null) {
            return ResearchSource.WEB;
        }
        for (Map.Entry<ResearchSource, List<String>> entry : DOMAINS.entrySet()) {
            for (String domain : entry.getValue()) {
                if (host.equals(domain) || host.endsWith("." + domain)) {
                    return entry.getKey();
                }
            }
        }
        return ResearchSource.WEB;
    }

    private static String extractHost(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String trimmed = url.trim();
        if (!trimmed.matches("(?i)^[a-z][a-z0-9+.\\-]*://.*")) {
            trimmed = "https://" + trimmed;
        }
        try {
            String host = URI.create(trimmed).getHost();
            return host == null ? null : host.toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
