package com.um.rainguard.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.ReviewAction;

import org.junit.Test;

public class StatusLabelTest {
    @Test
    public void duplicateReportIsNotShownAsSubmitted() {
        assertEquals("Duplicate", UIUtils.statusLabel(ReportStatus.DUPLICATE));
    }

    /** A new action without a label would show up in the history as just "Update". */
    @Test
    public void everyAdminActionHasItsOwnLabel() {
        for (ReviewAction action : ReviewAction.values()) {
            assertNotEquals(action.name(), "Update", UIUtils.actionLabel(action));
        }
    }
}
