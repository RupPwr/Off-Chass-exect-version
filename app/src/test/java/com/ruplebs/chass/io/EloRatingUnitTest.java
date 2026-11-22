package com.ruplebs.chass.io;

import org.junit.Assert;
import org.junit.Test;

public class EloRatingUnitTest {

    @Test
    public void allTwentyOneDifficultyLevelsUseConfiguredWinLossAndDrawPoints() {
        long playerRating = 1000L;

        for (int aiElo = 100; aiElo <= 2100; aiElo += 100) {
            int levelSteps = (aiElo - 100) / 100;

            Assert.assertEquals("Win delta at AI Elo " + aiElo,
                    3 + 2 * levelSteps,
                    LeaderboardRepository.calculateEloDelta(playerRating, aiElo, true, false));
            Assert.assertEquals("Loss delta at AI Elo " + aiElo,
                    -(5 + (69 * levelSteps + 10) / 20),
                    LeaderboardRepository.calculateEloDelta(playerRating, aiElo, false, false));
            Assert.assertEquals("Draw delta at AI Elo " + aiElo,
                    1 + levelSteps,
                    LeaderboardRepository.calculateEloDelta(playerRating, aiElo, false, true));
        }
    }

    @Test
    public void firstAndLastDifficultyLevelsMatchRequestedScoring() {
        Assert.assertEquals(3, LeaderboardRepository.calculateEloDelta(1000, 100, true, false));
        Assert.assertEquals(-5, LeaderboardRepository.calculateEloDelta(1000, 100, false, false));
        Assert.assertEquals(1, LeaderboardRepository.calculateEloDelta(1000, 100, false, true));

        Assert.assertEquals(43, LeaderboardRepository.calculateEloDelta(1000, 2100, true, false));
        Assert.assertEquals(-74, LeaderboardRepository.calculateEloDelta(1000, 2100, false, false));
        Assert.assertEquals(21, LeaderboardRepository.calculateEloDelta(1000, 2100, false, true));
    }

    @Test
    public void ratingDeltaIsClampedAtProfileBounds() {
        Assert.assertEquals(0, LeaderboardRepository.calculateEloDelta(0, 100, false, false));
        Assert.assertEquals(0, LeaderboardRepository.calculateEloDelta(2100, 2100, true, false));
    }
}
