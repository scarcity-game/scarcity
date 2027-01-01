package com.pessimisticit.scarcity.chat;

import com.pessimisticit.scarcity.resourcemodel.Channel;
import com.pessimisticit.scarcity.resourcemodel.ChannelPublisher;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The rooms, one per game. A change and its frame on the {@code chat} channel (docs/chat.md, "Live") are one
 * transaction, so subscribers hear exactly what was committed. A message is changed only under its row's lock, so no
 * revision is lost or written twice.
 */
@Service
public class ChatRoom {

    private static final Logger LOG = LoggerFactory.getLogger(ChatRoom.class);

    private final MessageRepository messageRepository;
    private final ChannelPublisher channelPublisher;
    private final ChatProperties chatProperties;
    private final ObjectMapper json;

    ChatRoom(MessageRepository messageRepository, ChannelPublisher channelPublisher, ChatProperties chatProperties,
            ObjectMapper json) {
        this.messageRepository = messageRepository;
        this.channelPublisher = channelPublisher;
        this.chatProperties = chatProperties;
        this.json = json;
    }

    /** The game's newest messages, oldest first. */
    List<ChatMessage> newest(String gameId) {
        return messageRepository.newest(gameId, chatProperties.history()).reversed();
    }

    /** Any user may read any message's. */
    MessageHistory historyOf(String gameId, long id) {
        return messageRepository.historyOf(gameId, id, chatProperties.history().retention())
                .orElseThrow(ChatRoom::notFound);
    }

    /**
     * @throws TooManyMessagesException over the sender's limit
     */
    @Transactional
    public ChatMessage post(String gameId, Sender sender, MessageText messageText) {
        countAgainstLimit(sender);
        return announce(gameId, messageRepository.insert(gameId, sender, messageText));
    }

    /**
     * The same text again changes nothing, and counts for nothing.
     *
     * @throws TooManyMessagesException over the sender's limit
     */
    @Transactional
    public ChatMessage edit(String gameId, long id, Sender sender, MessageText messageText) {
        ChatMessage chatMessage = own(gameId, id, sender);
        if (chatMessage.deletedAt() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "the message is deleted");
        }
        if (Objects.equals(chatMessage.text(), messageText.value())) {
            return chatMessage;
        }
        countAgainstLimit(sender);
        messageRepository.addRevision(id, messageText);
        return announce(gameId, id);
    }

    /** Deleting a deleted message changes nothing. */
    @Transactional
    public ChatMessage delete(String gameId, long id, Sender sender) {
        ChatMessage chatMessage = own(gameId, id, sender);
        if (chatMessage.deletedAt() != null) {
            return chatMessage;
        }
        messageRepository.markDeleted(id);
        return announce(gameId, id);
    }

    /** Every pod runs this; the rows go once. */
    @Scheduled(fixedDelayString = "${scarcity.chat.history.cleanup-interval}")
    void deleteExpired() {
        int deleted = messageRepository.deleteOlderThan(chatProperties.history().retention());
        if (deleted > 0) {
            LOG.info("deleted {} expired message(s)", deleted);
        }
    }

    /** The sender's own message of the game, locked for the rest of the transaction. */
    private ChatMessage own(String gameId, long id, Sender sender) {
        String owner = messageRepository.lock(gameId, id, chatProperties.history().retention())
                .orElseThrow(ChatRoom::notFound);
        if (!owner.equals(sender.userId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "the message is another user's");
        }
        return messageRepository.get(id);
    }

    private void countAgainstLimit(Sender sender) {
        messageRepository.lockSender(sender.userId());
        messageRepository.waitFor(sender.userId(), chatProperties.limit()).ifPresent(wait -> {
            throw new TooManyMessagesException(wait);
        });
    }

    /** Publishes the message as it is now, and returns it. */
    private ChatMessage announce(String gameId, long id) {
        ChatMessage chatMessage = messageRepository.get(id);
        ObjectNode frame = json.createObjectNode().put("type", "chat").put("game", gameId);
        frame.set("message", json.valueToTree(chatMessage));
        channelPublisher.publish(Channel.CHAT, json.writeValueAsString(frame));
        return chatMessage;
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "no such message");
    }
}
