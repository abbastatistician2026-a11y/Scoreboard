package com.gamenight.scorer.data

/** The games that come preloaded. Everything here can be edited or deleted in the Game library. */
object DefaultGames {
    fun all(): List<GameEntity> = listOf(
        GameEntity(
            name = "Head, Shoulders, Knees, Cup",
            rules = "Two players duel at a time. Touch your head, shoulders, knees, then grab the cup. " +
                "First to grab the cup wins the duel. Tap the winner's team.",
            timerSeconds = 0,
            scoringType = ScoringType.TAP.name,
            buttonsText = GameCodec.encodeButtons(listOf(ScoreButton("Won the duel", 1))),
        ),
        GameEntity(
            name = "Blindfolded Cup Walk",
            rules = "A blindfolded player is guided by teammates (voice only) to the finish. " +
                "Reaching the finish scores 10. Every cup touched on the way costs 1 point.",
            timerSeconds = 90,
            scoringType = ScoringType.TAP.name,
            buttonsText = GameCodec.encodeButtons(
                listOf(ScoreButton("Reached finish", 10), ScoreButton("Cup touched", -1)),
            ),
        ),
        GameEntity(
            name = "Blind Throw and Catch",
            rules = "One player throws balls, a blindfolded teammate catches them guided by voice. " +
                "Count the balls caught before time runs out. 1 point per ball.",
            timerSeconds = 60,
            scoringType = ScoringType.COUNT.name,
            pointsPerItem = 1,
            countLabel = "Balls caught",
        ),
        GameEntity(
            name = "Guess What I'm Drawing (on the back)",
            rules = "The drawer draws a word with a finger on a teammate's back. " +
                "If the teammate guesses it, the team scores 1 point.",
            timerSeconds = 0,
            scoringType = ScoringType.TAP.name,
            buttonsText = GameCodec.encodeButtons(listOf(ScoreButton("Correct drawing", 1))),
        ),
        GameEntity(
            name = "Guess It (picture quiz)",
            rules = "Show a picture. The team in turn gets 20 seconds to guess it: 10 points. " +
                "If they fail, other teams may steal for 5 points. Rounds: Song, Company, Place.",
            timerSeconds = 20,
            scoringType = ScoringType.TAP.name,
            buttonsText = GameCodec.encodeButtons(
                listOf(ScoreButton("Correct", 10), ScoreButton("Steal", 5)),
            ),
            roundsText = "Song,Company,Place",
        ),
        GameEntity(
            name = "Balance and Build the Cups",
            rules = "Build the tallest stable cup tower while balancing, within the time limit. " +
                "After the round, rank the teams: 1st 10, 2nd 7, 3rd 5, 4th 3.",
            timerSeconds = 60,
            scoringType = ScoringType.RANK.name,
            rankPointsText = GameCodec.encodeInts(listOf(10, 7, 5, 3)),
        ),
    )
}
