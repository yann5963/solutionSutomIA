package com.sutom.bot.service;

import com.sutom.bot.ai.SutomAgentService;
import com.sutom.bot.domain.GameState;
import com.sutom.bot.domain.LetterResult;
import com.sutom.bot.playwright.SutomPlaywrightService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class GameLoopRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(GameLoopRunner.class);
    private final SutomPlaywrightService playwrightService;
    private final SutomAgentService agentService;

    public GameLoopRunner(SutomPlaywrightService playwrightService, SutomAgentService agentService) {
        this.playwrightService = playwrightService;
        this.agentService = agentService;
    }

    @Override
    public void run(String... args) throws Exception {
        // Delay to allow everything to initialize (e.g. pgvector ingestion)
        Thread.sleep(5000);

        log.info("Starting Game Loop...");
        playwrightService.initGame();

        int length = playwrightService.getWordLength();
        char firstLetter = playwrightService.getFirstLetter();

        GameState state = new GameState(length, firstLetter);

        int maxAttempts = 6;
        int currentAttempt = 0;

        while (currentAttempt < maxAttempts && !state.isWon()) {
            log.info("--- Attempt {} / {} ---", currentAttempt + 1, maxAttempts);

            String wordToPlay = agentService.getNextWord(state);
            log.info("Agent decided to play: {}", wordToPlay);

            if (wordToPlay.length() != length) {
                log.warn("Agent played a word of wrong length. Expected {}, got {}. Retrying with padding or truncating.", length, wordToPlay.length());
                if (wordToPlay.length() < length) {
                    wordToPlay = String.format("%-" + length + "s", wordToPlay).replace(' ', 'A');
                } else {
                    wordToPlay = wordToPlay.substring(0, length);
                }
            }

            playwrightService.playWord(wordToPlay);

            List<LetterResult> results = playwrightService.readResults(currentAttempt, wordToPlay);
            state.addAttempt(results);

            if (state.isWon()) {
                log.info("Victory! The word was: {}", wordToPlay);
                break;
            }

            currentAttempt++;
        }

        if (!state.isWon()) {
            log.info("Game Over. Failed to find the word.");
        }

        // Keep the browser open for a bit to see the result
        Thread.sleep(5000);
        playwrightService.close();
    }
}
