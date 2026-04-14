package com.sutom.bot.domain;

import java.util.ArrayList;
import java.util.List;

public class GameState {
    private int wordLength;
    private char firstLetter;
    private List<List<LetterResult>> history = new ArrayList<>();

    public GameState(int wordLength, char firstLetter) {
        this.wordLength = wordLength;
        this.firstLetter = firstLetter;
    }

    public int getWordLength() {
        return wordLength;
    }

    public char getFirstLetter() {
        return firstLetter;
    }

    public List<List<LetterResult>> getHistory() {
        return history;
    }

    public void addAttempt(List<LetterResult> attemptResult) {
        history.add(attemptResult);
    }

    public boolean isWon() {
        if (history.isEmpty()) return false;
        List<LetterResult> lastAttempt = history.get(history.size() - 1);
        return lastAttempt.stream().allMatch(r -> r.status() == LetterStatus.CORRECT);
    }
}
