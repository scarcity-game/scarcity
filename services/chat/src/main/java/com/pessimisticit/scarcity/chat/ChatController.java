package com.pessimisticit.scarcity.chat;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** docs/chat.md, "HTTP". {@link SecurityConfig} lets only users in. */
@RestController
@RequestMapping("/api/chat/messages")
class ChatController {

    /** Far above 500 code points with every one escaped. */
    private static final int MAX_BODY_BYTES = 64 * 1024;

    private final ChatRoom chatRoom;
    private final ObjectMapper json;

    ChatController(ChatRoom chatRoom, ObjectMapper json) {
        this.chatRoom = chatRoom;
        this.json = json;
    }

    @GetMapping
    Listing newest() {
        return new Listing(chatRoom.newest());
    }

    @GetMapping("/{id}/history")
    MessageHistory historyOf(@PathVariable("id") long id) {
        return chatRoom.historyOf(id);
    }

    /**
     * Reads the body itself: Spring MVC and Jackson quote what they read in their logs and errors, and the text
     * must be in neither.
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    ChatMessage post(@AuthenticationPrincipal Jwt jwt, InputStream body) throws IOException {
        return chatRoom.post(sender(jwt), text(body.readNBytes(MAX_BODY_BYTES)));
    }

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    ChatMessage edit(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") long id, InputStream body)
            throws IOException {
        return chatRoom.edit(id, sender(jwt), text(body.readNBytes(MAX_BODY_BYTES)));
    }

    @DeleteMapping("/{id}")
    ChatMessage delete(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") long id) {
        return chatRoom.delete(id, sender(jwt));
    }

    private MessageText text(byte[] body) {
        JsonNode text;
        try {
            text = json.readTree(body).path("text");
        } catch (JacksonException e) {
            // Without the cause: its message quotes the body.
            throw new InvalidTextException("the body is not JSON");
        }
        if (!text.isString()) {
            throw new InvalidTextException("the body has no text string");
        }
        return MessageText.of(text.asString());
    }

    private static Sender sender(Jwt jwt) {
        return new Sender(jwt.getSubject(), jwt.getClaimAsString("username"));
    }

    record Listing(List<ChatMessage> messages) {
    }
}
