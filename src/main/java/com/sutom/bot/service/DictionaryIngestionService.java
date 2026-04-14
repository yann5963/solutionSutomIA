package com.sutom.bot.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class DictionaryIngestionService {

    private static final Logger log = LoggerFactory.getLogger(DictionaryIngestionService.class);
    private final VectorStore vectorStore;
    private final ResourceLoader resourceLoader;

    public DictionaryIngestionService(VectorStore vectorStore, ResourceLoader resourceLoader) {
        this.vectorStore = vectorStore;
        this.resourceLoader = resourceLoader;
    }

    @PostConstruct
    public void ingestDictionary() {
        log.info("Starting dictionary ingestion...");
        try {
            // Check if dictionary is already populated to avoid duplicate ingestion
            // This is a simple heuristic: we try to search for any document
            List<Document> existing = vectorStore.similaritySearch("A");
            if (!existing.isEmpty()) {
                log.info("Dictionary already ingested. Skipping.");
                return;
            }

            Resource resource = resourceLoader.getResource("classpath:dictionary.txt");
            if (!resource.exists()) {
                log.warn("dictionary.txt not found. Skipping ingestion.");
                return;
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                List<String> words = reader.lines()
                        .map(String::trim)
                        .filter(w -> !w.isEmpty())
                        .map(String::toUpperCase)
                        .collect(Collectors.toList());

                log.info("Found {} words to ingest.", words.size());

                List<Document> documents = new ArrayList<>();
                for (String word : words) {
                    Map<String, Object> metadata = Map.of(
                            "length", word.length(),
                            "first_letter", String.valueOf(word.charAt(0))
                    );

                    // We set the word itself as the content.
                    Document doc = new Document(word, metadata);
                    documents.add(doc);
                }

                // Batch add documents to avoid memory issues if dictionary is large
                int batchSize = 100;
                for (int i = 0; i < documents.size(); i += batchSize) {
                    int end = Math.min(documents.size(), i + batchSize);
                    List<Document> batch = documents.subList(i, end);
                    vectorStore.add(batch);
                    log.info("Ingested batch {} to {}...", i, end);
                }

                log.info("Dictionary ingestion completed.");
            }
        } catch (Exception e) {
            log.error("Error during dictionary ingestion", e);
        }
    }
}
