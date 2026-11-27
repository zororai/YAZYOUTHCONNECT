package com.yaz.youthconnect.chat;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import com.yaz.youthconnect.ai.HealthChatbotService;
import com.yaz.youthconnect.common.ApiResponse;
import com.yaz.youthconnect.common.Json;
import com.yaz.youthconnect.common.Pagination;
import com.yaz.youthconnect.common.RequestData;
import com.yaz.youthconnect.security.CurrentUser;
import com.yaz.youthconnect.users.User;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;

import tools.jackson.databind.ObjectMapper;

/** Health chatbot: one chat per user, messages, and the AI reply (optionally streamed as SSE). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "App - Chatbot")
public class ChatController {

    record MessageBody(@Schema(maxLength = 2000, example = "How can I prevent HIV?",
            requiredMode = Schema.RequiredMode.REQUIRED) String message,
                       @Schema(description = "true = text/event-stream response") Boolean stream) {
    }

    private final ChatRepository chats;
    private final ChatMessageRepository messages;
    private final HealthChatbotService chatbot;
    private final ObjectMapper json;

    public ChatController(ChatRepository chats, ChatMessageRepository messages, HealthChatbotService chatbot,
                          ObjectMapper json) {
        this.chats = chats;
        this.messages = messages;
        this.chatbot = chatbot;
        this.json = json;
    }

    /** Chat.get_or_create_user_chat. */
    private Chat chatFor(User user) {
        return chats.findByUserId(user.getId()).orElseGet(() -> {
            Chat c = new Chat();
            c.setUser(user);
            c.setTitle("Health Chat");
            return chats.save(c);
        });
    }

    /** ChatMessageSerializer. */
    private static Map<String, Object> message(ChatMessage m) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", m.getId());
        r.put("role", m.getRole());
        r.put("content", m.getContent());
        r.put("is_filtered", m.isFiltered());
        r.put("tokens_used", m.getTokensUsed());
        r.put("created_at", Json.dt(m.getCreatedAt()));
        return r;
    }

    @GetMapping("/chat/messages/")
    @Operation(summary = "Paginated messages, newest page first; each page is in chronological order")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Object> list(HttpServletRequest request) {
        User user = CurrentUser.get();
        Chat chat = chatFor(user);
        Specification<ChatMessage> spec = (r, q, cb) -> cb.equal(r.get("chat").get("id"), chat.getId());
        Page<ChatMessage> page = messages.findAll(spec, Pagination.pageable(request,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
        ResponseEntity<Object> response = Pagination.response(page, ChatController::message);
        Map<String, Object> body = (Map<String, Object>) response.getBody();
        body.put("message", "Messages retrieved successfully.");
        Map<String, Object> data = (Map<String, Object>) body.get("data");
        List<Object> records = new ArrayList<>((List<Object>) data.get("records"));
        java.util.Collections.reverse(records);
        data.put("records", records);
        return response;
    }

    @DeleteMapping("/chat/delete/")
    @Transactional
    @Operation(summary = "Clear the user's chat")
    public ResponseEntity<Object> delete() {
        User user = CurrentUser.get();
        try {
            Chat chat = chatFor(user);
            messages.deleteByChat(chat.getId());
            chat.setTitle("Health Chat");
            chats.save(chat);
            return ApiResponse.admin(200, "Chat deleted successfully");
        } catch (Exception e) {
            return ApiResponse.failure(500).message("Error deleting chat: " + e.getMessage())
                    .withoutStatusCode().build();
        }
    }

    @PostMapping("/chatbot/message/")
    @Operation(summary = "Ask the health chatbot (set stream=true for a text/event-stream response)",
            requestBody = @RequestBody(content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = MessageBody.class))))
    public ResponseEntity<?> send(RequestData data) {
        User user = CurrentUser.get();
        Map<String, Object> errors = new LinkedHashMap<>();
        String text = data.getString("message");
        if (!data.has("message")) {
            errors.put("message", List.of("This field is required."));
        } else if (text == null) {
            errors.put("message", List.of("This field may not be null."));
        } else if (text.trim().isEmpty()) {
            errors.put("message", List.of("This field may not be blank."));
        } else if (text.trim().length() > 2000) {
            errors.put("message", List.of("Ensure this field has no more than 2000 characters."));
        }
        boolean stream = false;
        if (data.has("stream")) {
            Object raw = data.get("stream");
            Boolean parsed = raw instanceof Boolean b ? b : parseBool(raw);
            if (parsed == null) {
                errors.put("stream", List.of("Must be a valid boolean."));
            } else {
                stream = parsed;
            }
        }
        if (!errors.isEmpty()) {
            return ApiResponse.failure(400).message("Invalid data provided").put("errors", errors)
                    .withoutStatusCode().build();
        }
        String message = text.trim();

        Chat chat;
        ChatMessage userMessage;
        List<Map<String, String>> history = new ArrayList<>();
        try {
            chat = chatFor(user);
            userMessage = save(chat, "user", message, false, 0);
            for (ChatMessage m : messages.conversation(chat.getId())) {
                history.add(Map.of("role", m.getRole(), "content", m.getContent()));
            }
            chatbot.requireConfigured();
        } catch (Exception e) {
            return ApiResponse.failure(500).message("Error processing message: " + e.getMessage())
                    .withoutStatusCode().build();
        }

        if (stream) {
            return streamReply(chat, message, history);
        }
        HealthChatbotService.Reply reply = chatbot.generateResponse(message, history);
        ChatMessage assistant = save(chat, "assistant", reply.response(), reply.isFiltered(), reply.tokensUsed());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("chat_id", chat.getId());
        body.put("user_message", message(userMessage));
        body.put("assistant_message", message(assistant));
        body.put("is_out_of_scope", reply.isOutOfScope());
        return ApiResponse.admin(200, "Response generated successfully", body);
    }

    private ResponseEntity<StreamingResponseBody> streamReply(Chat chat, String message,
                                                              List<Map<String, String>> history) {
        StreamingResponseBody body = out -> {
            StringBuilder full = new StringBuilder();
            try {
                HealthChatbotService.Reply reply = chatbot.streamResponse(message, history, piece -> {
                    full.append(piece);
                    Map<String, Object> chunk = new LinkedHashMap<>();
                    chunk.put("content", piece);
                    chunk.put("done", false);
                    send(out, chunk);
                });
                if (!reply.response().isEmpty()) {
                    // out-of-scope / error text arrives as a single "done" chunk in Django (not saved)
                    full.setLength(0);
                }
                if (!full.isEmpty()) {
                    save(chat, "assistant", full.toString(), reply.isFiltered(), reply.tokensUsed());
                }
                Map<String, Object> done = new LinkedHashMap<>();
                done.put("done", true);
                done.put("chat_id", chat.getId());
                done.put("tokens_used", reply.tokensUsed());
                done.put("is_out_of_scope", reply.isOutOfScope());
                send(out, done);
            } catch (Exception e) {
                Map<String, Object> error = new LinkedHashMap<>();
                error.put("error", e.getMessage());
                error.put("done", true);
                send(out, error);
            }
        };
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .header("Cache-Control", "no-cache")
                .header("Access-Control-Allow-Origin", "*")
                .header("Access-Control-Allow-Headers", "Cache-Control")
                .body(body);
    }

    private void send(OutputStream out, Map<String, Object> payload) {
        try {
            out.write(("data: " + json.writeValueAsString(payload) + "\n\n").getBytes(StandardCharsets.UTF_8));
            out.flush();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private ChatMessage save(Chat chat, String role, String content, boolean filtered, int tokens) {
        ChatMessage m = new ChatMessage();
        m.setChat(chat);
        m.setRole(role);
        m.setContent(content);
        m.setFiltered(filtered);
        m.setTokensUsed(tokens);
        return messages.save(m);
    }

    private static Boolean parseBool(Object raw) {
        if (raw == null) {
            return null;
        }
        return switch (String.valueOf(raw).trim()) {
            case "true", "True", "TRUE", "1", "yes", "on", "t", "y" -> true;
            case "false", "False", "FALSE", "0", "no", "off", "f", "n", "" -> false;
            default -> null;
        };
    }
}
