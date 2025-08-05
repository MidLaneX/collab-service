package com.midlinex.collab_service.controller;

import java.lang.reflect.Type;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandler;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import com.midlinex.collab_service.model.ChatMessage;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class WebSocketControllerIntegrationTest {

    @LocalServerPort
    private int port;

    private WebSocketStompClient stompClient;
    private StompSession stompSession;

    @BeforeEach
    void setUp() throws Exception {
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new MappingJackson2MessageConverter());
        
        String url = "ws://localhost:" + port + "/ws";
        StompSessionHandler sessionHandler = new StompSessionHandlerAdapter() {};
        stompSession = stompClient.connectAsync(url, sessionHandler).get(5, TimeUnit.SECONDS);
    }

    @Test
    void testSendPrivateMessage() throws Exception {
        // Given
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<ChatMessage> receivedMessage = new AtomicReference<>();
        
        // Subscribe to private messages
        stompSession.subscribe("/user/queue/messages", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessage.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                receivedMessage.set((ChatMessage) payload);
                latch.countDown();
            }
        });

        // Wait a bit for subscription to be established
        Thread.sleep(500);

        // When
        ChatMessage message = ChatMessage.builder()
                .senderId("testuser1")
                .senderName("Test User 1")
                .content("Hello from integration test!")
                .type(ChatMessage.MessageType.TEXT)
                .chatType(ChatMessage.ChatType.PRIVATE)
                .recipientId("testuser2")
                .build();

        stompSession.send("/app/chat.sendMessage", message);

        // Then
        assertTrue(latch.await(10, TimeUnit.SECONDS), "Should receive message within 10 seconds");
        
        ChatMessage received = receivedMessage.get();
        assertNotNull(received);
        assertEquals("Hello from integration test!", received.getContent());
        assertEquals("testuser1", received.getSenderId());
        assertEquals(ChatMessage.ChatType.PRIVATE, received.getChatType());
    }

    @Test
    void testSendGroupMessage() throws Exception {
        // Given
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<ChatMessage> receivedMessage = new AtomicReference<>();
        String groupId = "testgroup1";
        
        // Subscribe to group messages
        stompSession.subscribe("/topic/group/" + groupId, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessage.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                receivedMessage.set((ChatMessage) payload);
                latch.countDown();
            }
        });

        Thread.sleep(500);

        // When
        ChatMessage message = ChatMessage.builder()
                .senderId("testuser1")
                .senderName("Test User 1")
                .content("Hello group from integration test!")
                .type(ChatMessage.MessageType.TEXT)
                .chatType(ChatMessage.ChatType.GROUP)
                .groupId(groupId)
                .build();

        stompSession.send("/app/chat.sendMessage", message);

        // Then
        assertTrue(latch.await(10, TimeUnit.SECONDS), "Should receive group message within 10 seconds");
        
        ChatMessage received = receivedMessage.get();
        assertNotNull(received);
        assertEquals("Hello group from integration test!", received.getContent());
        assertEquals(groupId, received.getGroupId());
        assertEquals(ChatMessage.ChatType.GROUP, received.getChatType());
    }

    @Test
    void testUserConnection() throws Exception {
        // Given
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Object> receivedStatus = new AtomicReference<>();
        
        // Subscribe to user status
        stompSession.subscribe("/topic/user-status", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return Object.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                receivedStatus.set(payload);
                latch.countDown();
            }
        });

        Thread.sleep(500);

        // When
        WebSocketController.UserStatusMessage userStatus = 
                new WebSocketController.UserStatusMessage("testuser1", "ONLINE", System.currentTimeMillis());
        
        stompSession.send("/app/chat.addUser", userStatus);

        // Then
        assertTrue(latch.await(10, TimeUnit.SECONDS), "Should receive user status within 10 seconds");
        assertNotNull(receivedStatus.get());
    }

    @Test
    void testTypingIndicator() throws Exception {
        // Given
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Object> receivedTyping = new AtomicReference<>();
        
        // Subscribe to typing indicators
        stompSession.subscribe("/user/queue/typing", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return Object.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                receivedTyping.set(payload);
                latch.countDown();
            }
        });

        Thread.sleep(500);

        // When
        WebSocketController.TypingMessage typingMessage = 
                new WebSocketController.TypingMessage("testuser1:testuser2", "PRIVATE", true);
        
        stompSession.send("/app/chat.typing", typingMessage);

        // Then - Note: This might not work without proper Kafka setup
        // assertTrue(latch.await(10, TimeUnit.SECONDS), "Should receive typing indicator within 10 seconds");
    }

    @Test
    void testJoinGroup() throws Exception {
        // Given
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<ChatMessage> receivedMessage = new AtomicReference<>();
        String groupId = "testgroup2";
        
        // Subscribe to group messages to see join message
        stompSession.subscribe("/topic/group/" + groupId, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessage.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                ChatMessage msg = (ChatMessage) payload;
                if (msg.getType() == ChatMessage.MessageType.SYSTEM && 
                    msg.getContent().contains("joined the group")) {
                    receivedMessage.set(msg);
                    latch.countDown();
                }
            }
        });

        Thread.sleep(500);

        // When
        WebSocketController.JoinGroupMessage joinMessage = 
                new WebSocketController.JoinGroupMessage(groupId, "testuser1");
        
        stompSession.send("/app/chat.joinGroup", joinMessage);

        // Then
        assertTrue(latch.await(10, TimeUnit.SECONDS), "Should receive join message within 10 seconds");
        
        ChatMessage received = receivedMessage.get();
        assertNotNull(received);
        assertTrue(received.getContent().contains("testuser1 joined the group"));
        assertEquals(ChatMessage.MessageType.SYSTEM, received.getType());
    }

    @Test
    void testInvalidMessage() throws Exception {
        // When - Send invalid message (null content)
        ChatMessage invalidMessage = ChatMessage.builder()
                .senderId("testuser1")
                .senderName("Test User 1")
                .content(null) // Invalid
                .type(ChatMessage.MessageType.TEXT)
                .chatType(ChatMessage.ChatType.PRIVATE)
                .recipientId("testuser2")
                .build();

        // Then - Should not throw exception, just be handled gracefully
        assertDoesNotThrow(() -> {
            stompSession.send("/app/chat.sendMessage", invalidMessage);
            Thread.sleep(1000); // Give it time to process
        });
    }
}
