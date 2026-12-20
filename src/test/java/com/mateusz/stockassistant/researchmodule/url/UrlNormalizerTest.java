package com.mateusz.stockassistant.researchmodule.url;

import com.mateusz.stockassistant.utils.TestListener;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Listeners;
import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;

@Listeners(TestListener.class)
public class UrlNormalizerTest {

    private UrlNormalizer urlNormalizer;

    @BeforeMethod
    public void setUp() {
        urlNormalizer = new UrlNormalizer();
    }

    @DataProvider
    public Object[][] urls() {
        return new Object[][]{
                {"https://example.com/article", "https://example.com/article"},
                {"HTTPS://WWW.Example.COM/Article", "https://example.com/Article"},
                {"https://example.com/article/", "https://example.com/article"},
                {"https://example.com/", "https://example.com"},
                {"https://example.com/article#comments", "https://example.com/article"},
                {"https://example.com/a?utm_source=x&utm_medium=y&UTM_Campaign=z", "https://example.com/a"},
                {"https://example.com/a?fbclid=1&gclid=2&igshid=3&si=4&mibextid=5&ref=6&ref_src=7&share_id=8", "https://example.com/a"},
                {"https://example.com/a?b=2&a=1&utm_source=x", "https://example.com/a?a=1&b=2"},
                {"https://www.youtube.com/watch?v=abc123&si=tracking", "https://youtube.com/watch?v=abc123"},
                {"https://example.com:8080/a", "https://example.com:8080/a"},
                {"example.com/path", "https://example.com/path"},
                {"  https://example.com/a  ", "https://example.com/a"},
                {"https://example.com/a?q=hello%20world", "https://example.com/a?q=hello%20world"},
                {"https://example.com/a?", "https://example.com/a"},
                {"https://example.com/a?flag&utm_source=x", "https://example.com/a?flag"},
        };
    }

    @Test(dataProvider = "urls")
    public void shouldNormalize(String input, String expected) {
        String normalized = urlNormalizer.normalize(input);

        assertEquals(normalized, expected);
    }

    @Test
    public void shouldMatchSameLinkWithDifferentTrackingParams() {
        String first = urlNormalizer.normalize("https://www.facebook.com/post/1?mibextid=abc&utm_source=share");
        String second = urlNormalizer.normalize("https://facebook.com/post/1/?fbclid=xyz#top");

        assertEquals(first, second);
    }

    @Test
    public void shouldFallBackToTrimmedTextForUnparsableUrl() {
        String normalized = urlNormalizer.normalize(" https://exa mple.com/a b ");

        assertEquals(normalized, "https://exa mple.com/a b");
    }

    @Test(expectedExceptions = IllegalArgumentException.class)
    public void shouldRejectBlankUrl() {
        urlNormalizer.normalize("   ");
    }
}
