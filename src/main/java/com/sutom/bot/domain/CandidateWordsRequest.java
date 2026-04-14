package com.sutom.bot.domain;

import java.util.List;

public record CandidateWordsRequest(
    List<Character> includedLetters,
    List<Character> excludedLetters,
    String regexPattern, // e.g. "^P...S$"
    int wordLength,
    char firstLetter
) {
}
