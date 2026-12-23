package com.radicall.app.ui.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.radicall.app.domain.calls.CallOutcome;
import com.radicall.app.domain.calls.CallSession;
import com.radicall.app.domain.calls.MediaType;
import com.radicall.app.domain.users.User;
import com.radicall.app.ui.viewmodel.RecentsViewModel.TimeFilter;

import org.junit.Test;

import java.util.Calendar;
import java.util.Map;
import java.util.UUID;

public class RecentsViewModelTest {

    private static final UUID SELF_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID MAYA_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID CALL_ID = UUID.fromString("00000000-0000-4000-8000-000000000010");

    @Test
    public void computeStartMillisOrdersTodayWeekAndMonthBoundaries() {
        var cal = Calendar.getInstance();
        cal.set(2026, Calendar.DECEMBER, 17, 15, 30, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long now = cal.getTimeInMillis();

        long todayStart = RecentsViewModel.computeStartMillis(TimeFilter.TODAY, now);
        long weekStart = RecentsViewModel.computeStartMillis(TimeFilter.THIS_WEEK, now);
        long monthStart = RecentsViewModel.computeStartMillis(TimeFilter.THIS_MONTH, now);

        assertTrue(todayStart <= now);
        assertTrue(weekStart <= todayStart);
        assertTrue(monthStart <= todayStart);

        var monthCal = Calendar.getInstance();
        monthCal.setTimeInMillis(monthStart);
        assertEquals(1, monthCal.get(Calendar.DAY_OF_MONTH));
        assertEquals(0, monthCal.get(Calendar.HOUR_OF_DAY));
    }

    @Test
    public void toHistoryItemResolvesPeerAndMissedStatus() {
        var maya = new User(MAYA_ID, "Maya Chen", true);
        var missedIncoming = CallSession.incoming(CALL_ID, MAYA_ID, SELF_ID, MediaType.VIDEO, 1000L)
                .end(CallOutcome.TIMEOUT, 31_000L);
        var answeredOutgoing = CallSession.outgoing(CALL_ID, SELF_ID, MAYA_ID, MediaType.VIDEO, 2000L)
                .accept(3000L)
                .end(CallOutcome.ENDED, 10_000L);

        var missedItem = RecentsViewModel.toHistoryItem(missedIncoming, Map.of(MAYA_ID, maya));
        assertEquals("Maya Chen", missedItem.peerName());
        assertEquals(MAYA_ID, missedItem.peerId());
        assertTrue(missedItem.missed());

        var answeredItem = RecentsViewModel.toHistoryItem(answeredOutgoing, Map.of(MAYA_ID, maya));
        assertEquals("Maya Chen", answeredItem.peerName());
        assertFalse(answeredItem.missed());
    }
}
