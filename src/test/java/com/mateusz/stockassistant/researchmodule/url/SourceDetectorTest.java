package com.mateusz.stockassistant.researchmodule.url;

import com.mateusz.stockassistant.researchmodule.domain.ResearchSource;
import com.mateusz.stockassistant.utils.TestListener;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Listeners;
import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;

@Listeners(TestListener.class)
public class SourceDetectorTest {

    private SourceDetector sourceDetector;

    @BeforeMethod
    public void setUp() {
        sourceDetector = new SourceDetector();
    }

    @DataProvider
    public Object[][] urls() {
        return new Object[][]{
                {"https://www.facebook.com/groups/1/posts/2", ResearchSource.FACEBOOK},
                {"https://m.facebook.com/story.php?id=1", ResearchSource.FACEBOOK},
                {"https://fb.watch/abc", ResearchSource.FACEBOOK},
                {"https://www.reddit.com/r/stocks/comments/abc/title/", ResearchSource.REDDIT},
                {"https://old.reddit.com/r/stocks", ResearchSource.REDDIT},
                {"https://redd.it/abc", ResearchSource.REDDIT},
                {"https://www.youtube.com/watch?v=abc", ResearchSource.YOUTUBE},
                {"https://youtu.be/abc", ResearchSource.YOUTUBE},
                {"https://m.youtube.com/shorts/abc", ResearchSource.YOUTUBE},
                {"HTTPS://WWW.YOUTUBE.COM/watch?v=abc", ResearchSource.YOUTUBE},
                {"youtube.com/watch?v=abc", ResearchSource.YOUTUBE},
                {"https://www.bankier.pl/wiadomosc/abc", ResearchSource.WEB},
                {"https://notfacebook.com/abc", ResearchSource.WEB},
                {"https://facebook.com.evil.example/abc", ResearchSource.WEB},
                {"not a url", ResearchSource.WEB},
                {"", ResearchSource.WEB},
                {null, ResearchSource.WEB},
        };
    }

    @Test(dataProvider = "urls")
    public void shouldDetectSource(String url, ResearchSource expected) {
        ResearchSource detected = sourceDetector.detect(url);

        assertEquals(detected, expected);
    }
}
