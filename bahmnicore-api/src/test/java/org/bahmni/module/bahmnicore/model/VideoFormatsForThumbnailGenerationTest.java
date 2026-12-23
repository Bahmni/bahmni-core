package org.bahmni.module.bahmnicore.model;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VideoFormatsForThumbnailGenerationTest {

    @Test
    public void shouldAcceptEveryThumbnailFormatAsAnExactValueIgnoringCase() {
        for (String format : new String[]{"3gpp", "mp4", "mov", "MP4", "Mov"}) {
            assertTrue(format, VideoFormatsForThumbnailGeneration.isFormatSupported(format));
        }
    }

    @Test
    public void shouldRejectAFormatThatOnlyContainsAThumbnailFormat() {
        assertFalse(VideoFormatsForThumbnailGeneration.isFormatSupported("mp4.groovy"));
        assertFalse(VideoFormatsForThumbnailGeneration.isFormatSupported("mov.jsp"));
        assertFalse(VideoFormatsForThumbnailGeneration.isFormatSupported("xmp4"));
    }

    @Test
    public void shouldRejectUnsupportedBlankAndMissingFormats() {
        assertFalse(VideoFormatsForThumbnailGeneration.isFormatSupported("avi"));
        assertFalse(VideoFormatsForThumbnailGeneration.isFormatSupported(""));
        assertFalse(VideoFormatsForThumbnailGeneration.isFormatSupported(null));
    }
}
