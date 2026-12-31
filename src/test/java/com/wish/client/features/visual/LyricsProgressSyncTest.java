package com.wish.client.features.visual;

import com.wish.client.features.visual.LyricsManager.ProgressSyncState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LyricsProgressSyncTest {

    private static final long TRACK_DURATION_MS = 180_000L;

    @Test
    void quantizedOneSecondMprisUpdatesNeverSnapBackward() {
        long t0 = 1_000_000L;
        long[] reportedSamples = {1000L, 1000L, 1000L, 2000L, 2000L, 3000L, 3000L, 3000L, 4000L};

        ProgressSyncState state = LyricsManager.resolveProgressSync(
                ProgressSyncState.INITIAL, reportedSamples[0], TRACK_DURATION_MS, true, true, t0
        );
        long previousProgress = state.lastKnownProgressMs();

        for (int i = 1; i < reportedSamples.length; i++) {
            long now = t0 + (i * 400L);
            long reported = reportedSamples[i];
            state = LyricsManager.resolveProgressSync(state, reported, TRACK_DURATION_MS, true, false, now);

            assertTrue(state.lastKnownProgressMs() >= previousProgress,
                    "Progress snapped backward at sample " + i + ": " + previousProgress + " -> " + state.lastKnownProgressMs());
            assertTrue(Math.abs(state.lastKnownProgressMs() - (reportedSamples[0] + i * 400L)) <= 1000L,
                    "Progress drifted too far from true playback time at sample " + i);
            assertEquals(reported, state.lastReportedProgressMs());
            assertTrue(state.wasPlaying());
            previousProgress = state.lastKnownProgressMs();
        }
    }

    @Test
    void quantizedOneSecondUpdatesWithLatencyJitterStayMonotonic() {
        long t0 = 2_000_000L;
        long[] reportedSamples = {1006L, 1012L, 1004L, 2008L, 2003L, 2010L, 3005L};

        ProgressSyncState state = LyricsManager.resolveProgressSync(
                ProgressSyncState.INITIAL, reportedSamples[0], TRACK_DURATION_MS, true, true, t0
        );
        long previousProgress = state.lastKnownProgressMs();

        for (int i = 1; i < reportedSamples.length; i++) {
            long now = t0 + (i * 400L);
            state = LyricsManager.resolveProgressSync(state, reportedSamples[i], TRACK_DURATION_MS, true, false, now);

            assertTrue(state.lastKnownProgressMs() >= previousProgress,
                    "Progress snapped backward with latency jitter at sample " + i);
            previousProgress = state.lastKnownProgressMs();
        }
    }

    @Test
    void forwardSeekBeyondThresholdSnapsImmediately() {
        ProgressSyncState playing = new ProgressSyncState(10_000L, 50_000L, 10_000L, true);
        ProgressSyncState afterSeek = LyricsManager.resolveProgressSync(
                playing, 25_000L, TRACK_DURATION_MS, true, false, 50_400L
        );

        assertEquals(25_000L, afterSeek.lastKnownProgressMs());
        assertEquals(25_000L, afterSeek.lastReportedProgressMs());
        assertEquals(50_400L, afterSeek.lastKnownTimeMs());
        assertTrue(afterSeek.wasPlaying());
    }

    @Test
    void backwardSeekBeyondThresholdSnapsImmediately() {
        ProgressSyncState playing = new ProgressSyncState(25_000L, 50_000L, 25_000L, true);
        ProgressSyncState afterSeek = LyricsManager.resolveProgressSync(
                playing, 10_000L, TRACK_DURATION_MS, true, false, 50_400L
        );

        assertEquals(10_000L, afterSeek.lastKnownProgressMs());
        assertEquals(10_000L, afterSeek.lastReportedProgressMs());
        assertEquals(50_400L, afterSeek.lastKnownTimeMs());
        assertTrue(afterSeek.wasPlaying());
    }

    @Test
    void stallBeyondBackwardThresholdResyncsToReportedPosition() {
        ProgressSyncState playing = new ProgressSyncState(10_000L, 50_000L, 10_000L, true);
        ProgressSyncState afterStall = LyricsManager.resolveProgressSync(
                playing, 10_000L, TRACK_DURATION_MS, true, false, 51_600L
        );

        assertEquals(10_000L, afterStall.lastKnownProgressMs());
        assertEquals(10_000L, afterStall.lastReportedProgressMs());
        assertEquals(51_600L, afterStall.lastKnownTimeMs());
    }

    @Test
    void trackChangeResetsProgressAndReportedState() {
        ProgressSyncState previous = new ProgressSyncState(95_000L, 100_000L, 95_000L, true);

        ProgressSyncState changedPlaying = LyricsManager.resolveProgressSync(
                previous, 1_200L, TRACK_DURATION_MS, true, true, 100_400L
        );
        assertEquals(1_200L, changedPlaying.lastKnownProgressMs());
        assertEquals(1_200L, changedPlaying.lastReportedProgressMs());
        assertEquals(100_400L, changedPlaying.lastKnownTimeMs());
        assertTrue(changedPlaying.wasPlaying());

        ProgressSyncState changedPaused = LyricsManager.resolveProgressSync(
                changedPlaying, 0L, TRACK_DURATION_MS, false, true, 100_800L
        );
        assertEquals(0L, changedPaused.lastKnownProgressMs());
        assertEquals(-1L, changedPaused.lastReportedProgressMs());
        assertFalse(changedPaused.wasPlaying());
    }

    @Test
    void pauseAndResumeResyncsImmediatelyWithoutAddingPauseDuration() {
        ProgressSyncState playing = new ProgressSyncState(30_000L, 200_000L, 30_000L, true);

        ProgressSyncState paused = LyricsManager.resolveProgressSync(
                playing, 30_000L, TRACK_DURATION_MS, false, false, 200_400L
        );
        assertEquals(30_000L, paused.lastKnownProgressMs());
        assertEquals(-1L, paused.lastReportedProgressMs());
        assertFalse(paused.wasPlaying());

        ProgressSyncState resumed = LyricsManager.resolveProgressSync(
                paused, 30_000L, TRACK_DURATION_MS, true, false, 210_400L
        );
        assertEquals(30_000L, resumed.lastKnownProgressMs());
        assertEquals(30_000L, resumed.lastReportedProgressMs());
        assertEquals(210_400L, resumed.lastKnownTimeMs());
        assertTrue(resumed.wasPlaying());
    }

    @Test
    void negativeReportedProgressInterpolatesLocallyAndPreservesOnPauseResume() {
        ProgressSyncState playing = new ProgressSyncState(12_000L, 300_000L, -1L, true);

        ProgressSyncState advanced = LyricsManager.resolveProgressSync(
                playing, -1L, TRACK_DURATION_MS, true, false, 300_500L
        );
        assertEquals(12_500L, advanced.lastKnownProgressMs());
        assertEquals(-1L, advanced.lastReportedProgressMs());
        assertTrue(advanced.wasPlaying());

        ProgressSyncState paused = LyricsManager.resolveProgressSync(
                advanced, -1L, TRACK_DURATION_MS, false, false, 301_000L
        );
        assertEquals(12_500L, paused.lastKnownProgressMs());
        assertEquals(-1L, paused.lastReportedProgressMs());
        assertFalse(paused.wasPlaying());

        ProgressSyncState resumed = LyricsManager.resolveProgressSync(
                paused, -1L, TRACK_DURATION_MS, true, false, 305_000L
        );
        assertEquals(12_500L, resumed.lastKnownProgressMs());
        assertEquals(-1L, resumed.lastReportedProgressMs());
        assertEquals(305_000L, resumed.lastKnownTimeMs());
        assertTrue(resumed.wasPlaying());
    }

    @Test
    void clampSyncOffsetMsEnforcesBounds() {
        assertEquals(LyricsManager.MIN_SYNC_OFFSET_MS, LyricsManager.clampSyncOffsetMs(-5000));
        assertEquals(LyricsManager.MAX_SYNC_OFFSET_MS, LyricsManager.clampSyncOffsetMs(5000));
        assertEquals(-500, LyricsManager.clampSyncOffsetMs(-500));
        assertEquals(1000, LyricsManager.clampSyncOffsetMs(1000));
        assertEquals(0, LyricsManager.clampSyncOffsetMs(0));
    }
}
