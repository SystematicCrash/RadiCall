package com.radicall.app.ui.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class AvatarUtilsTest {

    @Test
    public void getInitialsHandlesSingleMultiAndBlankNames() {
        assertEquals("AR", AvatarUtils.getInitials("Alex Rivera"));
        assertEquals("MC", AvatarUtils.getInitials("Maya Lin Chen"));
        assertEquals("M", AvatarUtils.getInitials("Maya"));
        assertEquals("?", AvatarUtils.getInitials("   "));
        assertEquals("?", AvatarUtils.getInitials(null));
    }
}
