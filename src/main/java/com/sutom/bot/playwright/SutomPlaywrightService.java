package com.sutom.bot.playwright;

import com.microsoft.playwright.*;
import com.sutom.bot.domain.LetterResult;
import com.sutom.bot.domain.LetterStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;
import java.util.ArrayList;
import java.util.List;

@Service
public class SutomPlaywrightService {

    private static final Logger log = LoggerFactory.getLogger(SutomPlaywrightService.class);
    private Playwright playwright;
    private Browser browser;
    private Page page;

    public void initGame() {
        log.info("Initializing Playwright and starting game...");
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(false));
        page = browser.newPage();

        page.navigate("https://sutom.nocle.fr/#");
        log.info("Navigated to Sutom");

        // Wait for the main table to load
        page.waitForSelector("#grille");
    }

    public int getWordLength() {
        // Find the first row, count the cells
        Locator row = page.locator("#grille table tr").first();
        int length = row.locator("td").count();
        log.info("Detected word length: {}", length);
        return length;
    }

    public char getFirstLetter() {
        Locator firstCell = page.locator("#grille table tr").first().locator("td").first();
        String text = firstCell.innerText().trim();
        log.info("Detected first letter: {}", text);
        return text.charAt(0);
    }

    public void playWord(String word) {
        log.info("Playing word: {}", word);
        // Ensure keyboard focus is on the page. Sutom listens to keydown on window
        for (char c : word.toCharArray()) {
            page.keyboard().press(String.valueOf(c));
            page.waitForTimeout(50); // slight delay
        }
        page.keyboard().press("Enter");

        // Wait for animation to finish. The row will change class or children will change classes
        log.info("Waiting for animation...");
        page.waitForTimeout(3000); // Wait 3s for animation to complete
    }

    public List<LetterResult> readResults(int attemptIndex, String playedWord) {
        log.info("Reading results for attempt: {}", attemptIndex);
        List<LetterResult> results = new ArrayList<>();

        // Attempt index is 0-based, nth-child is 1-based
        Locator row = page.locator("#grille table tr").nth(attemptIndex);
        Locator cells = row.locator("td");

        int count = cells.count();
        for (int i = 0; i < count; i++) {
            Locator cell = cells.nth(i);
            String className = cell.getAttribute("class");
            String letter = cell.innerText().trim();

            // Note: sometimes letter is empty if it's still animating, but we waited.
            // If the inner text is missing, we use the playedWord
            char actualLetter = (letter != null && !letter.isEmpty()) ? letter.charAt(0) : playedWord.charAt(i);

            LetterStatus status;
            if (className != null && className.contains("bien-place")) {
                status = LetterStatus.CORRECT;
            } else if (className != null && className.contains("mal-place")) {
                status = LetterStatus.MISPLACED;
            } else {
                status = LetterStatus.ABSENT;
            }

            results.add(new LetterResult(actualLetter, i, status));
        }

        return results;
    }

    @PreDestroy
    public void close() {
        if (browser != null) {
            browser.close();
        }
        if (playwright != null) {
            playwright.close();
        }
    }
}
