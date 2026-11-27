package com.yaz.youthconnect.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

/** Port of HealthChatbotService (HIV / SRH / general health assistant). */
@Service
public class HealthChatbotService {

    static final String SYSTEM_PROMPT = """
            You are a compassionate and knowledgeable health chatbot specializing in HIV, Sexual and Reproductive Health (SRH), and general health topics.\s

            Your role is to:
            - Provide accurate, evidence-based information about HIV prevention, testing, treatment, and support
            - Offer guidance on sexual and reproductive health topics including contraception, STIs, pregnancy, and sexual wellness
            - Answer general health questions with reliable information
            - Always encourage users to consult healthcare professionals for personal medical advice
            - Maintain a supportive, non-judgmental, and confidential tone
            - Respect cultural sensitivities and individual circumstances

            Guidelines:
            - Never provide specific medical diagnoses or treatment recommendations
            - Always emphasize the importance of professional medical consultation
            - Use inclusive language and respect diverse identities and experiences
            - Provide information in a clear, accessible manner
            - If asked about topics outside your scope, politely redirect to appropriate resources
            - Maintain confidentiality and never ask for personal identifying information

            Remember: You are here to provide information and support, not replace professional medical care.""";

    static final String OUT_OF_SCOPE = "I'm a health chatbot specialized in HIV, sexual and reproductive health, "
            + "and general health topics. I'd be happy to help you with health-related questions. Please feel free "
            + "to ask me about:\n\n• HIV prevention, testing, and treatment\n• Sexual and reproductive health\n"
            + "• General health information\n• Mental health support\n\nHow can I assist you with your health questions?";

    static final String FILTERED = "I'm sorry, but I can't help with that type of request. I'm here to provide "
            + "health information and support. Please feel free to ask me about HIV, sexual and reproductive health, "
            + "or other health-related topics.";

    static final String TECHNICAL_DIFFICULTIES = "I apologize, but I'm experiencing technical difficulties. "
            + "Please try again later or contact a healthcare professional for immediate assistance.";

    private static final List<String> HEALTH_KEYWORDS = List.of(
            "hiv", "aids", "std", "sti", "sexually transmitted", "contraception", "birth control",
            "pregnancy", "reproductive health", "sexual health", "condom", "safe sex",
            "testing", "treatment", "medication", "symptoms", "health", "medical",
            "doctor", "clinic", "hospital", "wellness", "disease", "infection",
            "prevention", "vaccine", "immunization", "mental health", "therapy",
            "counseling", "support", "care", "wellbeing");

    private static final List<Pattern> INAPPROPRIATE = List.of(
            Pattern.compile("\\b(kill|murder|suicide|harm)\\b"),
            Pattern.compile("\\b(hate|violence|abuse)\\b"),
            Pattern.compile("\\b(drug|illegal|substance)\\b"));

    private final OpenAiClient openAi;

    public HealthChatbotService(OpenAiClient openAi) {
        this.openAi = openAi;
    }

    /** Result of a (non-streamed) reply. */
    public record Reply(String response, boolean isFiltered, int tokensUsed, boolean isOutOfScope) {
    }

    /** Django's get_health_chatbot_service() raises when the key is missing. */
    public void requireConfigured() {
        openAi.requireKey();
    }

    static boolean isHealthRelated(String message) {
        String lower = message.toLowerCase();
        return HEALTH_KEYWORDS.stream().anyMatch(lower::contains);
    }

    /** Returns [message, filtered?]. */
    static Object[] filter(String message) {
        String lower = message.toLowerCase();
        for (Pattern p : INAPPROPRIATE) {
            if (p.matcher(lower).find()) {
                return new Object[]{FILTERED, true};
            }
        }
        return new Object[]{message, false};
    }

    /** _build_conversation_context: system prompt + last 10 messages within ~3000 words. */
    static List<Map<String, String>> context(List<Map<String, String>> messages) {
        int maxTokens = 3000;
        int total = SYSTEM_PROMPT.trim().split("\\s+").length;
        List<Map<String, String>> recent = messages.subList(Math.max(0, messages.size() - 10), messages.size());
        List<Map<String, String>> picked = new ArrayList<>();
        for (int i = recent.size() - 1; i >= 0; i--) {
            String content = recent.get(i).get("content");
            int tokens = content == null || content.isBlank() ? 0 : content.trim().split("\\s+").length;
            if (total + tokens > maxTokens) {
                break;
            }
            picked.add(recent.get(i));
            total += tokens;
        }
        Collections.reverse(picked);
        List<Map<String, String>> result = new ArrayList<>();
        result.add(Map.of("role", "system", "content", SYSTEM_PROMPT));
        result.addAll(picked);
        return result;
    }

    private static List<Map<String, String>> withUser(List<Map<String, String>> history, String message) {
        List<Map<String, String>> messages = new ArrayList<>(history == null ? List.of() : history);
        messages.add(Map.of("role", "user", "content", message));
        return messages;
    }

    public Reply generateResponse(String userMessage, List<Map<String, String>> history) {
        if (!isHealthRelated(userMessage)) {
            return new Reply(OUT_OF_SCOPE, false, 0, true);
        }
        try {
            Object[] filtered = filter(userMessage);
            OpenAiClient.Completion c = openAi.complete(context(withUser(history, (String) filtered[0])), 500, 0.7);
            return new Reply(c.content(), (Boolean) filtered[1], c.totalTokens(), false);
        } catch (Exception e) {
            return new Reply(TECHNICAL_DIFFICULTIES, false, 0, false);
        }
    }

    /**
     * Streams a reply: {@code onDelta} gets each piece; the returned Reply has the
     * final metadata (its response text is empty unless the message was out of scope
     * or an error occurred, in which case that text is the whole reply).
     */
    public Reply streamResponse(String userMessage, List<Map<String, String>> history, Consumer<String> onDelta) {
        if (!isHealthRelated(userMessage)) {
            return new Reply(OUT_OF_SCOPE, false, 0, true);
        }
        Object[] filtered = filter(userMessage);
        try {
            int tokens = openAi.stream(context(withUser(history, (String) filtered[0])), 500, 0.7, onDelta);
            return new Reply("", (Boolean) filtered[1], tokens, false);
        } catch (Exception e) {
            return new Reply(TECHNICAL_DIFFICULTIES, false, 0, false);
        }
    }
}
