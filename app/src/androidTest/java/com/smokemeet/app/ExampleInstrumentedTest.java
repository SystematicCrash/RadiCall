package com.smokemeet.app;

import static org.junit.Assert.assertEquals;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Instrumented tests for SmokeMeet.
 */
@RunWith(AndroidJUnit4.class)
public class ExampleInstrumentedTest {

    @Test
    public void useAppContext() {
        var appContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals("com.smokemeet.app", appContext.getPackageName());
    }
}
