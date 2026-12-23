package org.bahmni.module.bahmnicore.model;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VideoFormatsTest {

    @Test
    public void shouldAcceptEverySupportedFormatAsAnExactValue() {
        for (String format : new String[]{"ogg", "3gpp", "mp4", "mpeg", "wmv", "avi", "mov", "flv", "webm", "mkv"}) {
            assertTrue(format, VideoFormats.isFormatSupported(format));
        }
    }

    @Test
    public void shouldIgnoreCaseWhenMatchingAFormat() {
        assertTrue(VideoFormats.isFormatSupported("MP4"));
        assertTrue(VideoFormats.isFormatSupported("Avi"));
    }

    @Test
    public void shouldRejectAFormatThatOnlyContainsASupportedFormat() {
        assertFalse(VideoFormats.isFormatSupported("avi.groovy"));
        assertFalse(VideoFormats.isFormatSupported("AVI.GROOVY"));
        assertFalse(VideoFormats.isFormatSupported("mp4.jsp"));
        assertFalse(VideoFormats.isFormatSupported("xmp4"));
        assertFalse(VideoFormats.isFormatSupported("mp4x"));
        assertFalse(VideoFormats.isFormatSupported(".mp4"));
        assertFalse(VideoFormats.isFormatSupported("mp4 "));
    }

    @Test
    public void shouldRejectUnsupportedBlankAndMissingFormats() {
        assertFalse(VideoFormats.isFormatSupported("groovy"));
        assertFalse(VideoFormats.isFormatSupported(""));
        assertFalse(VideoFormats.isFormatSupported(null));
    }
}
