package com.sutom.bot.ai;

import com.sutom.bot.domain.GameState;
import com.sutom.bot.domain.LetterResult;
import com.sutom.bot.domain.LetterStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class SutomAgentService {

    private static final Logger log = LoggerFactory.getLogger(SutomAgentService.class);
    private final ChatClient chatClient;

    public SutomAgentService(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    public String getNextWord(GameState gameState) {
        log.info("Agent is reasoning for next word...");

        String prompt = buildPrompt(gameState);
        log.debug("Prompt to LLM:\n{}", prompt);

        // We enable function calling for 'findCandidateWords'
        String response = chatClient.prompt()
                .user(prompt)
                .functions("findCandidateWords")
                .call()
                .content();

        log.info("Agent raw response: {}", response);

        return extractWordFromResponse(response, gameState.getWordLength());
    }

    private String extractWordFromResponse(String response, int expectedLength) {
        // The LLM might return a sentence. We try to find the word.
        // Usually, we ask it to just output the word, or we parse it.
        // We'll strip punctuation and find the first word of the expected length.
        String[] words = response.replaceAll("[^a-zA-Z]", " ").split("\\s+");
        for (String w : words) {
            if (w.length() == expectedLength) {
                return w.toUpperCase();
            }
        }
        return "ERROR"; // Fallback
    }

    private String buildPrompt(GameState state) {
        StringBuilder sb = new StringBuilder();
        sb.append("Tu es un expert du jeu Sutom. Tu dois trouver un mot caché.\n");
        sb.append("Règles actuelles :\n");
        sb.append("- Longueur du mot : ").append(state.getWordLength()).append("\n");
        sb.append("- Première lettre : ").append(state.getFirstLetter()).append("\n");

        if (state.getHistory().isEmpty()) {
            sb.append("\nC'est le premier essai. Utilise l'outil 'findCandidateWords' pour trouver un bon mot.\n");
        } else {
            sb.append("\nHistorique des essais :\n");

            Set<Character> excluded = new HashSet<>();
            Set<Character> included = new HashSet<>();
            char[] regex = new char[state.getWordLength()];
            for(int i=0; i<state.getWordLength(); i++) regex[i] = '.';
            regex[0] = state.getFirstLetter();

            int attempt = 1;
            for (List<LetterResult> res : state.getHistory()) {
                sb.append("Essai ").append(attempt++).append(":\n");
                for (LetterResult lr : res) {
                    if (lr.status() == LetterStatus.CORRECT) {
                        regex[lr.index()] = lr.letter();
                        included.add(lr.letter());
                    } else if (lr.status() == LetterStatus.MISPLACED) {
                        included.add(lr.letter());
                    } else if (lr.status() == LetterStatus.ABSENT) {
                        // only exclude if not already found as correct or misplaced elsewhere
                        excluded.add(lr.letter());
                    }
                }
            }

            // Clean excluded letters if they are actually included somewhere else
            excluded.removeAll(included);

            sb.append("\nAnalyse :\n");
            sb.append("Lettres incluses : ").append(included).append("\n");
            sb.append("Lettres exclues : ").append(excluded).append("\n");
            sb.append("Pattern Regex connu : ^").append(new String(regex)).append("$\n");

            sb.append("\nUtilise l'outil 'findCandidateWords' avec ces paramètres pour trouver une liste de mots possibles, ");
            sb.append("puis choisis le meilleur mot stratégique parmi cette liste.\n");
        }

        sb.append("\nTA RÉPONSE DOIT CONTENIR UNIQUEMENT LE MOT QUE TU VEUX JOUER. AUCUN TEXTE SUPPLÉMENTAIRE.");

        return sb.toString();
    }
}
