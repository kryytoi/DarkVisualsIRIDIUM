package com.example.darkiridium.client.media;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NowPlayingBridgeTest {
    private static final long START = 1_800_000_000_000L;

    @Test
    void retainsMillisecondsAndAccountsForDeliveryDelay() {
        var snapshot = NowPlayingBridge.parseSnapshot(sample("Трек", true, 12_345, START, START), null, START + 200);

        assertEquals(12_620, snapshot.smoothedPositionMs(START + 275));
        assertEquals(START + 200, snapshot.updatedAtMs);
    }

    @Test
    void repeatedTimelineReportsKeepTimeAdvancing() {
        var snapshot = NowPlayingBridge.parseSnapshot(sample("Трек", true, 0, START, START), null, START);
        for (int i = 1; i <= 100; i++) {
            long now = START + i * 300L;
            snapshot = NowPlayingBridge.parseSnapshot(sample("Трек", true, 0, now, START), snapshot, now);
            assertEquals(i * 300L, snapshot.smoothedPositionMs(now));
        }
        assertEquals(START + 30_000, snapshot.updatedAtMs);
    }

    @Test
    void enablingMidTrackUsesTimelineUpdateTime() {
        long now = START + 30_000;
        var snapshot = NowPlayingBridge.parseSnapshot(sample("Трек", true, 10_000, now, START), null, now);

        assertEquals(40_000, snapshot.smoothedPositionMs(now));
        assertEquals(40_500, snapshot.smoothedPositionMs(now + 500));
    }

    @Test
    void seekingToZeroResetsTimeImmediately() {
        var before = NowPlayingBridge.parseSnapshot(sample("Трек", true, 60_000, START, START), null, START);
        long seekAt = START + 300;
        var after = NowPlayingBridge.parseSnapshot(sample("Трек", true, 0, seekAt, seekAt), before, seekAt);

        assertEquals(0, after.smoothedPositionMs(seekAt));
        assertEquals(500, after.smoothedPositionMs(seekAt + 500));
    }

    @Test
    void pausingWithAnUnchangedReportFreezesAtCurrentTimeAndResumeExcludesPause() {
        var playing = NowPlayingBridge.parseSnapshot(sample("Трек", true, 10_000, START, START), null, START);
        long pauseAt = START + 1000;
        var paused = NowPlayingBridge.parseSnapshot(sample("Трек", false, 10_000, pauseAt, START), playing, pauseAt);
        assertEquals(11_000, paused.smoothedPositionMs(pauseAt + 60_000));

        long resumeAt = pauseAt + 60_000;
        var resumed = NowPlayingBridge.parseSnapshot(sample("Трек", true, 10_000, resumeAt, START), paused, resumeAt);
        assertEquals(11_000, resumed.smoothedPositionMs(resumeAt));
        assertEquals(11_500, resumed.smoothedPositionMs(resumeAt + 500));
    }

    @Test
    void seekingWhilePausedUsesReportedPositionWithoutAdvancing() {
        var before = NowPlayingBridge.parseSnapshot(sample("Трек", false, 60_000, START, START), null, START);
        long seekAt = START + 300;
        var after = NowPlayingBridge.parseSnapshot(sample("Трек", false, 0, seekAt, seekAt), before, seekAt);

        assertEquals(0, after.smoothedPositionMs(seekAt + 60_000));
    }

    @Test
    void playbackRateIsAppliedAndTimeStopsAtDuration() {
        JsonObject accelerated = sample("Трек", true, 299_000, START, START);
        accelerated.addProperty("rate", 2.0);
        var snapshot = NowPlayingBridge.parseSnapshot(accelerated, null, START);

        assertEquals(299_500, snapshot.smoothedPositionMs(START + 250));
        assertEquals(300_000, snapshot.smoothedPositionMs(START + 2000));
    }

    @Test
    void changingTitleBeforeTimelineArrivesDoesNotReuseOldTracksTime() {
        var before = NowPlayingBridge.parseSnapshot(sample("Старый", true, 60_000, START, START), null, START);
        long now = START + 300;
        var changed = NowPlayingBridge.parseSnapshot(sample("Новый", true, 60_000, now, START), before, now);
        assertEquals(0, changed.smoothedPositionMs(now));

        long newTimelineAt = now + 300;
        var ready = NowPlayingBridge.parseSnapshot(sample("Новый", true, 300, newTimelineAt, newTimelineAt), changed, newTimelineAt);
        assertEquals(300, ready.smoothedPositionMs(newTimelineAt));
    }

    @Test
    void legacySecondsAreSupportedAndMissingPositionStaysUnknown() {
        JsonObject legacy = new JsonObject();
        legacy.addProperty("title", "Трек");
        legacy.addProperty("playing", true);
        legacy.addProperty("pos", 12);
        legacy.addProperty("dur", 180);
        var snapshot = NowPlayingBridge.parseSnapshot(legacy, null, START);
        assertEquals(12_525, snapshot.smoothedPositionMs(START + 525));
        assertEquals(180, snapshot.durationSec);

        legacy.remove("pos");
        var unknown = NowPlayingBridge.parseSnapshot(legacy, null, START);
        assertEquals(-1, unknown.smoothedPositionMs(START + 500));
    }

    @Test
    void metadataWhitespaceAndNullFieldsDoNotCreateFalseTrackChanges() {
        JsonObject original = sample("Трек", true, 0, START, START);
        var before = NowPlayingBridge.parseSnapshot(original, null, START);
        JsonObject noisy = sample(" \tТрек\n", true, 0, START + 300, START);
        noisy.add("thumb", com.google.gson.JsonNull.INSTANCE);
        var after = NowPlayingBridge.parseSnapshot(noisy, before, START + 300);

        assertEquals("Трек", after.title);
        assertEquals(300, after.smoothedPositionMs(START + 300));
        assertEquals("", after.thumbPath);
    }

    private static JsonObject sample(String title, boolean playing, long position, long readAt, long timelineAt) {
        JsonObject object = new JsonObject();
        object.addProperty("title", title);
        object.addProperty("artist", "Исполнитель");
        object.addProperty("app", "Плеер");
        object.addProperty("playing", playing);
        object.addProperty("posms", position);
        object.addProperty("durms", 300_000);
        object.addProperty("read", readAt);
        object.addProperty("timeline", timelineAt);
        return object;
    }
}
