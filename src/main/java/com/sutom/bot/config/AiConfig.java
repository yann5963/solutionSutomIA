package com.sutom.bot.config;

import com.sutom.bot.domain.CandidateWordsRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.document.Document;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Description;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.ai.vectorstore.filter.Filter.Expression;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

@Configuration
public class AiConfig {

    private static final Logger log = LoggerFactory.getLogger(AiConfig.class);

    @Bean
    @Description("Finds candidate words in the dictionary matching the given rules (length, first letter, and regex/letters).")
    public Function<CandidateWordsRequest, List<String>> findCandidateWords(VectorStore vectorStore) {
        return request -> {
            log.info("Tool 'findCandidateWords' called with request: {}", request);

            FilterExpressionBuilder b = new FilterExpressionBuilder();
            Expression filter = b.and(
                b.eq("length", request.wordLength()),
                b.eq("first_letter", String.valueOf(request.firstLetter()))
            ).build();

            // We do a search with the regex pattern as the "query" to help vector matching,
            // and filter by metadata.
            String query = request.regexPattern() != null ? request.regexPattern() : String.valueOf(request.firstLetter());

            List<Document> docs = vectorStore.similaritySearch(
                    SearchRequest.query(query)
                            .withTopK(50)
                            .withFilterExpression(filter)
            );

            // Post-filter logic: Since vector store might just return similar docs,
            // we enforce strict rules here if we have a regex or excluded letters.
            List<String> candidates = docs.stream()
                    .map(Document::getContent)
                    .filter(word -> isValid(word, request))
                    .limit(10)
                    .collect(Collectors.toList());

            log.info("Found {} candidate words.", candidates.size());
            return candidates;
        };
    }

    private boolean isValid(String word, CandidateWordsRequest request) {
        if (word.length() != request.wordLength()) return false;

        if (request.regexPattern() != null && !request.regexPattern().isEmpty()) {
            if (!word.matches(request.regexPattern())) {
                return false;
            }
        }

        if (request.excludedLetters() != null) {
            for (char c : request.excludedLetters()) {
                if (word.indexOf(c) >= 0) return false;
            }
        }

        if (request.includedLetters() != null) {
            for (char c : request.includedLetters()) {
                if (word.indexOf(c) < 0) return false;
            }
        }

        return true;
    }
}
