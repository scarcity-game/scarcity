package com.pessimisticit.scarcity.chat;

import com.pessimisticit.scarcity.resourcemodel.Channel;
import com.pessimisticit.scarcity.resourcemodel.ChannelPublisher;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The room. A change and its frame on the {@code chat} channel (docs/chat.md, "Live") are one transaction, so
 * subscribers hear exactly what was committed.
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

    /** The newest messages, oldest first. */
    List<ChatMessage> history() {
        return messageRepository.newest(chatProperties.history()).reversed();
    }

    /**
     * @throws TooManyMessagesException over the sender's limit
     */
    @Transactional
    public ChatMessage post(Sender sender, MessageText messageText) {
        messageRepository.lockSender(sender.userId());
        messageRepository.waitFor(sender.userId(), chatProperties.limit()).ifPresent(wait -> {
            throw new TooManyMessagesException(wait);
        });
        ChatMessage chatMessage = messageRepository.insert(sender, messageText);
        ObjectNode frame = frame("chat");
        frame.set("message", json.valueToTree(chatMessage));
        publish(frame);
        return chatMessage;
    }

    /** Deletes the message, if it is still there. */
    @Transactional
    public void delete(long id, Sender admin) {
        if (messageRepository.delete(id)) {
            publish(frame("chat-deleted").put("id", id));
            LOG.info("message {} deleted by user {}", id, admin.userId());
        }
    }

    /** Every pod runs this; the rows go once. */
    @Scheduled(fixedDelayString = "${scarcity.chat.history.cleanup-interval}")
    void deleteExpired() {
        int deleted = messageRepository.deleteOlderThan(chatProperties.history().retention());
        if (deleted > 0) {
            LOG.info("deleted {} expired message(s)", deleted);
        }
    }

    private ObjectNode frame(String type) {
        return json.createObjectNode().put("type", type);
    }

    private void publish(ObjectNode frame) {
        channelPublisher.publish(Channel.CHAT, json.writeValueAsString(frame));
    }
}
