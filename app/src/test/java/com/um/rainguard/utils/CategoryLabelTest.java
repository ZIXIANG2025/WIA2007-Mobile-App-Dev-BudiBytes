package com.um.rainguard.utils;

import static org.junit.Assert.assertEquals;

import com.um.rainguard.data.model.ReportCategory;

import org.junit.Test;

public class CategoryLabelTest {
    /** A category without its own label would silently be saved as Other. */
    @Test
    public void everyCategorySurvivesTheReportForm() {
        for (ReportCategory category : ReportCategory.values()) {
            assertEquals(category, UIUtils.categoryFromLabel(UIUtils.categoryLabel(category)));
        }
    }
}
