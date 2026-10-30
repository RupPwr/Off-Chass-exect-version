package com.ruplebs.chass.io;

import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * हैप्टिक वाइब्रेशन प्रबंधक इकाई परीक्षण (HapticManager Unit Tests):
 * HapticManager की प्रारंभिक स्थिति, ऑन/ऑफ टॉगल कार्यप्रणाली, विभिन्न चेस इवेंट्स
 * (Move, Capture, Check, Checkmate) तथा सुरक्षात्मक अपवाद प्रबंधन का परीक्षण करता है।
 */
public class HapticManagerTest {

    private HapticManager hapticManager;

    /**
     * प्रत्येक परीक्षण से पूर्व निष्पादित सेटअप विधि: नल कॉन्टेक्स्ट के साथ सुरक्षित इनिशियलाइज़ेशन।
     */
    @Before
    public void setUp() {
        hapticManager = new HapticManager(null);
    }

    /**
     * परीक्षण करता है कि HapticManager डिफ़ॉल्ट रूप से सक्षम (Enabled = true) है।
     */
    @Test
    public void testDefaultStateIsEnabled() {
        assertNotNull("HapticManager instance must not be null", hapticManager);
        assertTrue("HapticManager should be enabled by default", hapticManager.isEnabled());
    }

    /**
     * परीक्षण करता है कि सेटिंग्स टॉगल के माध्यम से वाइब्रेशन को चालू और बंद (Enable / Disable) किया जा सकता है।
     */
    @Test
    public void testSetEnabledToggle() {
        hapticManager.setEnabled(false);
        assertFalse("HapticManager should be disabled after setEnabled(false)", hapticManager.isEnabled());

        hapticManager.setEnabled(true);
        assertTrue("HapticManager should be re-enabled after setEnabled(true)", hapticManager.isEnabled());
    }

    /**
     * परीक्षण करता है कि जब वाइब्रेशन अक्षम (Disabled) हो, तो कोई भी इवेंट कॉल क्रैश नहीं होता।
     */
    @Test
    public void testPlayEventsWhenDisabledDoNotCrash() {
        hapticManager.setEnabled(false);

        for (ChessGame.MoveEvent event : ChessGame.MoveEvent.values()) {
            hapticManager.play(event);
        }

        hapticManager.playTick();
        hapticManager.playError();
        hapticManager.vibrateCustom(100L);
        hapticManager.vibrateCustom(-50L);
    }

    /**
     * परीक्षण करता है कि जब वाइब्रेशन सक्षम हो, तब भी बिना भौतिक वाइब्रेटर के सभी चेस इवेंट्स सुरक्षित चलते हैं।
     */
    @Test
    public void testPlayAllMoveEventsSafely() {
        hapticManager.setEnabled(true);

        hapticManager.play(ChessGame.MoveEvent.NORMAL);
        hapticManager.play(ChessGame.MoveEvent.CASTLE);
        hapticManager.play(ChessGame.MoveEvent.CAPTURE);
        hapticManager.play(ChessGame.MoveEvent.CHECK);
        hapticManager.play(ChessGame.MoveEvent.CHECKMATE);
        hapticManager.play(ChessGame.MoveEvent.PROMOTION);
        hapticManager.play(ChessGame.MoveEvent.DRAW);
        hapticManager.play(null); // Null event check

        hapticManager.playTick();
        hapticManager.playError();
        hapticManager.vibrateCustom(50L);
    }

    /**
     * परीक्षण करता है कि SharedPreferences में वाइब्रेशन के लिए सही कुंजी ("haptic_enabled") मौजूद है।
     */
    @Test
    public void testHapticPreferenceKeyConsistency() {
        assertEquals("haptic_enabled", MainActivity.KEY_HAPTIC);
    }
}

