package com.sutom.bot.domain;

public record LetterResult(
    char letter,
    int index,
    LetterStatus status
) {
}
