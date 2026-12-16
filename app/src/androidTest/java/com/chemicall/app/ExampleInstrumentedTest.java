package com.chemicall.app;

import static org.junit.Assert.assertEquals;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Instrumented tests for ChemiCall.
 */
@RunWith(AndroidJUnit4.class)
public class ExampleInstrumentedTest {

    @Test
    public void useAppContext() {
        var appContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals("com.chemicall.app", appContext.getPackageName());
    }
}
