package com.momostack.app

import com.momostack.app.feature.screenshotvault.ExtractedUrls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtractedUrlsTest {
    @Test fun httpsAndHttp() {
        assertEquals(listOf("https://example.com/a", "http://foo.io/b"),
            ExtractedUrls.extract("see https://example.com/a and http://foo.io/b end"))
    }
    @Test fun wwwNormalized() {
        assertEquals(listOf("https://www.example.com/x"), ExtractedUrls.extract("go www.example.com/x"))
    }
    @Test fun bareDomainWithPath() {
        assertEquals(listOf("https://example.com/path?q=1"), ExtractedUrls.extract("open example.com/path?q=1 now"))
    }
    @Test fun trailingPunctuationTrimmed() {
        assertEquals(listOf("https://example.com/a"), ExtractedUrls.extract("(https://example.com/a)."))
    }
    @Test fun dedupeOrderPreserved() {
        assertEquals(listOf("https://Example.com", "https://other.io"),
            ExtractedUrls.extract("https://Example.com https://other.io https://example.com"))
    }
    @Test fun noneFound() { assertTrue(ExtractedUrls.extract("no links here").isEmpty()) }
    @Test fun falsePositivesRejected() {
        assertTrue(ExtractedUrls.extract("version 1.3.0 photo.jpg e.g. something name@example.com").isEmpty())
    }
    @Test fun multipleInBlob() {
        assertEquals(2, ExtractedUrls.extract("a.com\nb.io/path").size)
    }
}
