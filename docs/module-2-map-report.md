# Module 2 | Campus hazard map

## FR2.1 – Finding a hazard on campus

We used a campus diagram so students can check locations without loading map tiles. Each pin stays in the same place when the list is sorted or filtered. Students can tap a pin to see a report or select a spot to start a new one. The diagram shows relative positions on campus. It does not provide live GPS navigation or street-level zoom.

## FR2.2 – Filtering reports

The map opens with all public reports. Students can narrow the results by zone, category, risk, status and time. For example, selecting KK8 and Last 24 hours shows reports created in KK8 during the previous 24 hours. Last 7 days covers a rolling week. Both options include reports created exactly at the cutoff. A new verification does not reset the report time. The same selection controls the pins and the list. Tapping All in the shortcut row clears all five filters.

## FR2.3 – Evidence and privacy

The original plan included evidence in the public pin details. A photo could show a face or a student ID, and a description could include contact details. We therefore kept the report time, hazard type and status visible and left photos and free-text descriptions out of the public view. Moderators can inspect the evidence in the report details.

## Manual check with test data

1. Use a test account with two verified reports at different locations in the same zone, one created 5 hours ago and one 48 hours ago. Keep a third report older than 7 days and one pending report in that zone.
2. Select the zone. All should show the three public reports. Last 24 hours should leave only the newest one. Last 7 days should show two. Compare both the pins and the cards. The pending report must stay hidden.
3. Select a risk level with no matching reports. Check the empty message, rotate the device and check the filters again. Tap the All shortcut and check that all five controls reset.
4. Open a pin with a test photo and a distinctive description. Check that neither appears publicly. Sign in as a moderator and check the same report in report details.
5. Record the build, device, actual counts and screenshots. Do not include real student information.
