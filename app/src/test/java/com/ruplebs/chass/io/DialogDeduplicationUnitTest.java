package com.ruplebs.chass.io;

import org.junit.Assert;
import org.junit.Test;

/**
 * Unit tests validating modal dialog deduplication, single active popup constraint,
 * rapid double-click debounce logic, and child dialog restoration.
 */
public class DialogDeduplicationUnitTest {

    public static class DialogControllerSimulator {
        public static final long DEBOUNCE_MS = 450L;

        private Object activeDialog = null;
        private long lastDialogLaunchTime = 0L;

        public boolean isAnyDialogShowing() {
            return activeDialog != null;
        }

        public Object getActiveDialog() {
            return activeDialog;
        }

        public boolean requestShowDialog(Object dialog, long currentTimeMs, boolean allowChild) {
            if (dialog == null) return false;

            if (currentTimeMs - lastDialogLaunchTime < DEBOUNCE_MS) {
                return false; // Debounced rapid double click
            }

            if (activeDialog != null && !allowChild) {
                return false; // Duplicate popup prevented
            }

            lastDialogLaunchTime = currentTimeMs;
            activeDialog = dialog;
            return true;
        }

        public void dismissDialog(Object dialog, Object parentDialogToRestore) {
            if (activeDialog == dialog) {
                activeDialog = parentDialogToRestore;
            }
        }
    }

    @Test
    public void testRapidDoubleClickDebounceRejection() {
        DialogControllerSimulator controller = new DialogControllerSimulator();
        Object boardThemeDialog1 = new Object();
        Object boardThemeDialog2 = new Object();

        long t0 = 1000L;
        // First tap at t0
        boolean firstTapSuccess = controller.requestShowDialog(boardThemeDialog1, t0, false);
        Assert.assertTrue("First tap should successfully launch dialog", firstTapSuccess);
        Assert.assertTrue("Dialog must be showing", controller.isAnyDialogShowing());
        Assert.assertEquals(boardThemeDialog1, controller.getActiveDialog());

        // Rapid double tap 100ms later (within 450ms debounce window)
        long t1 = t0 + 100L;
        boolean secondTapSuccess = controller.requestShowDialog(boardThemeDialog2, t1, false);
        Assert.assertFalse("Rapid second tap within debounce interval must be rejected", secondTapSuccess);
        Assert.assertEquals("Active dialog must remain the first dialog", boardThemeDialog1, controller.getActiveDialog());
    }

    @Test
    public void testDuplicatePopupBlockedWhenDialogActive() {
        DialogControllerSimulator controller = new DialogControllerSimulator();
        Object pieceThemeDialog = new Object();
        Object settingsAnotherDialog = new Object();

        long t0 = 1000L;
        Assert.assertTrue(controller.requestShowDialog(pieceThemeDialog, t0, false));

        // Attempting to open another dialog after debounce time has passed, but while pieceThemeDialog is still open
        long t2 = t0 + 1000L;
        boolean anotherDialogSuccess = controller.requestShowDialog(settingsAnotherDialog, t2, false);
        Assert.assertFalse("Cannot open another dialog while one dialog is already active", anotherDialogSuccess);
        Assert.assertEquals(pieceThemeDialog, controller.getActiveDialog());
    }

    @Test
    public void testDismissalAllowsSubsequentDialogLaunch() {
        DialogControllerSimulator controller = new DialogControllerSimulator();
        Object boardDialog = new Object();
        Object pieceDialog = new Object();

        long t0 = 1000L;
        Assert.assertTrue(controller.requestShowDialog(boardDialog, t0, false));

        // Dismiss the board dialog
        controller.dismissDialog(boardDialog, null);
        Assert.assertFalse("No dialog should be showing after dismissal", controller.isAnyDialogShowing());

        // Now piece dialog should open cleanly after debounce
        long t1 = t0 + 500L;
        boolean pieceSuccess = controller.requestShowDialog(pieceDialog, t1, false);
        Assert.assertTrue("Piece dialog should launch after previous dialog dismissed", pieceSuccess);
        Assert.assertEquals(pieceDialog, controller.getActiveDialog());
    }

    @Test
    public void testChildDialogLifecycle_AvatarPickerFromProfile() {
        DialogControllerSimulator controller = new DialogControllerSimulator();
        Object profileDialog = new Object();
        Object avatarPickerDialog = new Object();

        long t0 = 1000L;
        Assert.assertTrue(controller.requestShowDialog(profileDialog, t0, false));

        // Open avatar picker as allowed child dialog
        long t1 = t0 + 600L;
        boolean avatarPickerSuccess = controller.requestShowDialog(avatarPickerDialog, t1, true);
        Assert.assertTrue("Avatar picker child dialog should be allowed", avatarPickerSuccess);
        Assert.assertEquals("Active dialog is now avatar picker", avatarPickerDialog, controller.getActiveDialog());

        // Dismiss avatar picker -> should restore profile dialog as active
        controller.dismissDialog(avatarPickerDialog, profileDialog);
        Assert.assertTrue("Profile dialog must still be active after child dismissal", controller.isAnyDialogShowing());
        Assert.assertEquals("Active dialog is restored to profile dialog", profileDialog, controller.getActiveDialog());

        // Dismiss profile dialog -> no dialog active
        controller.dismissDialog(profileDialog, null);
        Assert.assertFalse("No dialog showing after parent dismissal", controller.isAnyDialogShowing());
    }
}

